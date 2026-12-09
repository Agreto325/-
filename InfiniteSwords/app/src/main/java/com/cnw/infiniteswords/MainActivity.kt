package com.cnw.infiniteswords

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.*
import kotlin.random.Random
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.rewarded.Reward
import com.yandex.mobile.ads.rewarded.RewardedAd
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoader
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener

class MainActivity : Activity() {
    private val board = IntArray(25)
    private var isEnglish = false
    private var languageCode = "ru"
    private var coins = 40.0
    private var adIncomeBoostUntil = 0L
    private var adBossRewardBoostPending = false
    private var rewardedAdLoader: RewardedAdLoader? = null
    private var rewardedAd: RewardedAd? = null
    private var pendingAdReward: String? = null
    private var activeAdReward: String? = null
    private var isRewardedAdLoading = false
    private var rewardGrantedForCurrentAd = false
    private var adPromptElapsedMs = 0L
    private var adPromptDialog: AlertDialog? = null
    private val rewardedAdUnitId = "R-M-20619783-1"
    private var reincarnationPoints = 0
    private var reincarnationMultiplier = 1.0
    private var maxSwordTier = 30
    private var artifactSlotCount = 3
    private var selected = -1
    private var incomeLevel = 0
    private var damageLevel = 0
    private var speedLevel = 0
    private var bossWins = 0
    private var bossHpLeft = -1.0
    private var bossHpMax = -1.0
    private var bossHpStage = -1
    private var bossHpLegacyFraction = -1.0
    private var mana = 100.0
    private var manaCapacityLevel = 0
    private var manaRegenLevel = 0
    private var lastManaTimestamp = System.currentTimeMillis()
    private var heroHp = 100
    private var heroLevel = 1
    private var heroXp = 0L
    private var heroVitalityLevel = 0
    private var heroPowerLevel = 0
    private var heroArmorLevel = 0
    private var heroVampirismLevel = 0
    private var heroCritDamageLevel = 0
    private var heroCritChanceLevel = 0
    private val artifactInventory = mutableListOf<Artifact>()
    private val equippedArtifactIds = linkedSetOf<Long>()
    private var heroSkillStrike = 0
    private var heroSkillShield = 0
    private var heroSkillHeal = 0
    private var strikeCooldown = 0
    private var shieldCooldown = 0
    private var healCooldown = 0
    private var shieldCharges = 0
    private var bossAnimHitNext = false
    private var bossAnimCriticalNext = false
    private var bossAnimAbilityNext: String? = null
    private var bossAnimAttackNext = false
    private val swordEnhancements = IntArray(1001)
    // Per-tier shop purchase counters make every repeat purchase progressively more expensive.
    private val shopPurchaseCounts = IntArray(1001)
    private var selectedSwordTier = 1
    private var previewUpgrade = false
    private var previewSeed = 104729
    private var lastTick = System.currentTimeMillis()
    private var lastSaveTimestamp = System.currentTimeMillis()
    @Volatile private var isActivityDestroyed = false
    private var activeTab = 0
    private var pageScrollView: ScrollView? = null
    private var bossView: BossView? = null
    private var heroPagePortrait: HeroView? = null
    private var heroPageStatsView: TextView? = null
    private var heroPageXpTextView: TextView? = null
    private var heroPageXpBar: ProgressBar? = null
    private var heroPageManaTextView: TextView? = null
    private var heroPageManaBar: ProgressBar? = null
    private var bossPageStatusView: TextView? = null
    private var bossPageNameView: TextView? = null
    private var bossPageEventView: TextView? = null
    private var bossPageCombatFeedbackView: TextView? = null
    private var bossPageHpBar: ProgressBar? = null
    private var bossPageHpTextView: TextView? = null
    private var bossPageQuickButton: Button? = null
    private var bossPageStrikeButton: Button? = null
    private var bossVisualEncounter = -1
    private var bossPageShieldButton: Button? = null
    private var bossPageHealButton: Button? = null
    private var spawnElapsed = 0L
    private var localSwordAi: LocalSwordAI? = null
    private var arsenalPreviewView: Sword3DView? = null
    private lateinit var goldStat: TextView
    private lateinit var incomeStat: TextView
    private lateinit var resourceStat: TextView
    private lateinit var progressStat: TextView
    private lateinit var boardGrid: GridLayout
    private lateinit var boardCells: Array<SwordCellView>
    private lateinit var info: TextView
    private lateinit var aiStatus: TextView
    private lateinit var heroView: HeroView
    private lateinit var heroStats: TextView
    private lateinit var heroXpText: TextView
    private lateinit var heroXpBar: ProgressBar
    private lateinit var heroHpBar: ProgressBar
    private lateinit var shopButton: Button
    private lateinit var forgeScreen: View
    private val handler = Handler(Looper.getMainLooper())
    private var soundEnabled = true

    private fun playSound(kind: String) {
        if (!soundEnabled || isActivityDestroyed) return
        GameAudio.play(kind)
    }
    private val tick = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val elapsed = ((now - lastTick).coerceAtLeast(0L) / 1000.0).coerceAtMost(60.0)
            lastTick = now
            if (!isRewardedAdShowing && adPromptDialog?.isShowing != true) {
                adPromptElapsedMs += (elapsed * 1000.0).toLong()
                if (adPromptElapsedMs >= 8L * 60L * 1000L) {
                    adPromptElapsedMs = 0L
                    showAdPromptDialog()
                }
            }
            coins += passiveIncome() * elapsed
            heroHp = (heroHp + (heroHpRegenPerSecond() * elapsed).toInt()).coerceAtMost(heroMaxHp())
            mana = (mana + manaRegenPerSecond() * elapsed).coerceAtMost(maxMana())
            lastManaTimestamp = now
            spawnElapsed += (elapsed * 1000).toLong()
            val interval = spawnIntervalMs()
            if (spawnElapsed >= interval && board.any { it == 0 }) {
                spawnSword()
                spawnElapsed %= interval
            }
            refreshUi()
            if (now - lastSaveTimestamp >= 5000L) saveGame()
            handler.postDelayed(this, 1000)
        }
    }

    private data class Boss(val design: BossBlueprint) {
        val name: String get() = design.nameRu
        val hp: Double get() = design.hp
        val armor: Double get() = design.armor
        val reward: Double get() = design.reward
    }
    private data class Artifact(val id: Long, val rarity: String, val kind: String, val value: Int, val type: String = "RING")

    private fun bossFor(index: Int): Boss =
        Boss(BossGenerator.generate(index, totalDamageValue()))

    /** Fixes the generated max HP for this encounter and keeps old integer saves. */
    private fun currentBoss(): Boss {
        val generated = bossFor(bossWins)
        if (bossHpStage != bossWins || !bossHpMax.isFinite() || bossHpMax <= 0.0) {
            val previousHp = bossHpLeft
            bossHpMax = generated.hp
            bossHpLeft = when {
                bossHpLegacyFraction in 0.0..1.0 -> bossHpMax * bossHpLegacyFraction
                previousHp > 0.0 && previousHp.isFinite() -> min(previousHp, bossHpMax)
                else -> bossHpMax
            }
            bossHpLegacyFraction = -1.0
            bossHpStage = bossWins
            saveBossProgress()
        }
        return Boss(generated.design.copy(hp = bossHpMax))
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isActivityDestroyed = false
        val screenWidth = resources.configuration.screenWidthDp
        val screenHeight = resources.configuration.screenHeightDp
        loadGame()
        window.statusBarColor = Color.rgb(9, 12, 29)
        window.navigationBarColor = Color.rgb(9, 12, 29)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(if (screenHeight < 700) 8 else 12), dp(5), dp(if (screenHeight < 700) 8 else 12), dp(5))
            setBackgroundColor(Color.rgb(9, 12, 29))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(this).apply {
            text = "INFINITE SWORDS 3D"
            textSize = if (screenWidth < 360) 17f else 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD); letterSpacing = .05f
        }, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(makeButton("⚙", false).apply {
            textSize = 20f; setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(dp(48), dp(42)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(44)))
        fun resourceCardView(): TextView = TextView(this).apply {
            textSize = 11f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(dp(5), dp(6), dp(5), dp(6))
            background = GradientDrawable().apply { setColor(Color.rgb(17,27,54)); cornerRadius = dp(9).toFloat(); setStroke(dp(1),Color.rgb(43,62,96)) }
        }
        val economyRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        goldStat = resourceCardView(); incomeStat = resourceCardView()
        economyRow.addView(goldStat, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(2),dp(2),dp(2),dp(2)) })
        economyRow.addView(incomeStat, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(2),dp(2),dp(2),dp(2)) })
        root.addView(economyRow)
        val metaRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        resourceStat = resourceCardView(); progressStat = resourceCardView()
        metaRow.addView(resourceStat, LinearLayout.LayoutParams(0, dp(32), 1f).apply { setMargins(dp(2),dp(1),dp(2),dp(2)) })
        metaRow.addView(progressStat, LinearLayout.LayoutParams(0, dp(32), 1f).apply { setMargins(dp(2),dp(1),dp(2),dp(2)) })
        root.addView(metaRow)
        aiStatus = TextView(this).apply {
            text = "ЛОКАЛЬНЫЙ ИИ · ПРОВЕРКА"
            textSize = 10f; setTextColor(Color.rgb(118, 207, 255)); gravity = Gravity.CENTER
        }
        root.addView(aiStatus, LinearLayout.LayoutParams(-1, dp(20)))
        heroView = HeroView(this)
        heroStats = TextView(this).apply { textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD }
        heroHpBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = heroMaxHp(); progress = heroHp
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(68, 211, 142))
        }
        val heroPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = GradientDrawable().apply { setColor(Color.rgb(17,27,54)); cornerRadius = dp(14).toFloat() }
        }
        heroPanel.addView(heroView, LinearLayout.LayoutParams(dp(76), dp(86)))
        heroView.contentDescription = if (isEnglish) "Open equipment" else "Открыть снаряжение"
        heroView.setOnClickListener { showEquipment() }
        val heroInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10),0,0,0) }
        heroInfo.addView(heroStats)
        heroXpText = TextView(this).apply { textSize = 10f; setTextColor(Color.rgb(151, 174, 220)) }
        heroInfo.addView(heroXpText)
        heroXpBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; progress = xpProgress()
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(91, 174, 255))
        }
        heroInfo.addView(heroXpBar, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(3) })
        heroInfo.addView(heroHpBar, LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(5) })
        heroPanel.addView(heroInfo, LinearLayout.LayoutParams(0,-2,1f))
        root.addView(heroPanel, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(5); bottomMargin = dp(5) })
        info = TextView(this).apply {
            textSize = 11f; setTextColor(Color.rgb(183, 199, 235)); gravity = Gravity.CENTER
            setPadding(2, 5, 2, 5)
        }
        root.addView(info, LinearLayout.LayoutParams(-1, -2))
        val boardTitle = TextView(this).apply {
            text = if (isEnglish) "FORGE BOARD · 5 × 5" else "ПОЛЕ КУЗНИ · 5 × 5"; textSize = 13f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(7), 0, dp(6))
        }
        root.addView(boardTitle, LinearLayout.LayoutParams(-1, -2))
        root.addView(makeButton(if (isEnglish) "REMOVE SELECTED SWORD" else "УДАЛИТЬ ВЫБРАННЫЙ МЕЧ", false).apply {
            textSize = 10f
            setOnClickListener {
                if (selected in board.indices && board[selected] > 0) {
                    board[selected] = 0; selected = -1; refreshUi(); saveGame()
                } else Unit
            }
        }, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(2); bottomMargin = dp(3) })
        boardGrid = GridLayout(this).apply {
            rowCount = 5; columnCount = 5; alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
        }
        val horizontalPadding = if (screenWidth < 360) 8 else 12
        val widthBudget = screenWidth - horizontalPadding * 2 - 20
        val widthCell = widthBudget / 5 - 4
        val heightBudget = (screenHeight - 390).coerceAtLeast(220)
        val heightCell = heightBudget / 5 - 4
        val cellSize = min(widthCell, heightCell).coerceIn(40, 72)
        boardCells = Array(25) { index ->
            SwordCellView(this, { onCellTap(index) }, { source -> onCellDrop(source, index) }).also { cell ->
                cell.id = index
                boardGrid.addView(cell, GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(cellSize)
                    columnSpec = GridLayout.spec(index % 5, 1f)
                    rowSpec = GridLayout.spec(index / 5, 1f)
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                })
            }
        }
        root.addView(boardGrid, LinearLayout.LayoutParams(-1, -2))
        val forgeScroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }
        forgeScreen = screenWithDock(forgeScroll, 0)
        translateTree(forgeScreen)
        setContentView(forgeScreen)
        refreshUi()
        initializeRewardedAds()
        loadLocalAiModel()
        lastTick = System.currentTimeMillis()
        handler.postDelayed(tick, 1000)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun translateText(source: String): String {
        if (!isEnglish) return source
        val exact = mapOf(
            "КУЗНИЦА МАСТЕРСТВА" to "MASTERY FORGE",
            "Сначала осмотри меч и будущую форму. Покупка происходит только по отдельной кнопке." to "Inspect the sword and preview its next form before buying.",
            "МАГАЗИН МЕЧЕЙ" to "SWORD SHOP",
            "Выбери уровень меча, чтобы добавить его на свободную клетку поля." to "Choose a sword tier to summon it onto an empty board cell.",
            "Достигни 3-го уровня меча, чтобы открыть магазин." to "Reach sword tier 3 to unlock the shop.",
            "УЛУЧШЕНИЯ ИГРОВЫХ СИСТЕМ" to "SYSTEM UPGRADES",
            "УЛУЧШЕНИЯ" to "UPGRADES",
            "ТЕКУЩИЕ ХАРАКТЕРИСТИКИ" to "CURRENT STATS",
            "ТЕКУЩИЙ МЕЧ" to "CURRENT SWORD",
            "ПОСЛЕ УЛУЧШЕНИЯ" to "AFTER UPGRADE",
            "Внешний вид" to "Appearance",
            "вариант №" to "design #",
            "Доход" to "Income",
            "Урон" to "Damage",
            "за удар" to "per hit",
            "Очки реинкарнации" to "Rebirth points",
            "не тратятся" to "are not spent",
            "Так будет выглядеть меч после покупки. Очки пока не списываются." to "This is how the sword will look after purchase. No points are spent in preview.",
            "УЛУЧШЕНИЕ:" to "UPGRADE:",
            "ранг мастерства" to "mastery rank",
            "ПРИЗВАТЬ МЕЧ УРОВНЯ" to "SUMMON TIER",
            "МЕЧ УРОВНЯ" to "SWORD TIER",
            "МЕЧ УЛУЧШЕН" to "SWORD UPGRADED",
            "УР." to "LV.",
            "ОЧКИ РЕИНКАРНАЦИИ:" to "REBIRTH POINTS:",
            "ПОСТОЯННЫЙ БОНУС:" to "PERMANENT BONUS:",
            "ТЕКУЩИЕ ХАРАКТЕРИСТИКИ" to "CURRENT STATS",
            "ТЕКУЩИЙ МЕЧ" to "CURRENT SWORD",
            "ПОСЛЕ УЛУЧШЕНИЯ" to "AFTER UPGRADE",
            "ПРЕДПРОСМОТР" to "PREVIEW",
            "Внешний вид" to "Appearance",
            "вариант №" to "design #",
            "Доход" to "Income",
            "Урон" to "Damage",
            "за удар" to "per hit",
            "Очки реинкарнации" to "Rebirth points",
            "не тратятся" to "are not spent",
            "УЛУЧШЕНИЕ:" to "UPGRADE:",
            "ранг мастерства" to "mastery rank",
            "ПРИЗВАТЬ МЕЧ УРОВНЯ" to "SUMMON TIER",
            "МЕЧ УРОВНЯ" to "SWORD TIER",
            "МЕЧ УЛУЧШЕН" to "SWORD UPGRADED",
            "УРОВЕНЬ " to "LEVEL ",
            "ОБЩИЙ БОНУС" to "GLOBAL BONUS",
            "СЛЕД. УРОВЕНЬ" to "NEXT LEVEL",
            "СИЛА" to "POWER",
            "ЖИВУЧЕСТЬ" to "VITALITY",
            "Интервал появления:" to "Spawn interval:",
            "Множитель урона мечей:" to "Sword damage multiplier:",
            "Каждый уровень добавляет" to "Each level adds",
            "к базовому урону мечей." to "to base sword damage.",
            "Множитель пассивного дохода:" to "Passive income multiplier:",
            "к базовому доходу." to "to base income.",
            "Максимальное здоровье:" to "Maximum health:",
            "Восстановление:" to "Regeneration:",
            "Дополнительный урон героя за удар:" to "Bonus hero damage per hit:",
            "Улучшение даёт ещё" to "Upgrade adds another",
            "СНАЧАЛА ПОБЕДИ БОССА ИЛИ ДОСТИГНИ 6-ГО УРОВНЯ МЕЧА" to "DEFEAT A BOSS OR REACH SWORD TIER 6 FIRST",
            "ГЕРОЙ ОТСТУПИЛ, НО УРОН БОССУ СОХРАНЁН" to "HERO RETREATED, BUT BOSS DAMAGE WAS SAVED",
            "НАГРАДА ЗА БОССА" to "BOSS REWARD",
            "ВОЗРОЖДЕНИЕ ЗАВЕРШЕНО" to "REBIRTH COMPLETE",
            "МЕЧ ОБЪЕДИНЁН" to "SWORDS MERGED",
            "БЕССМЕРТИЕ" to "IMMORTALITY",
            "Скорость уже достигла предела" to "Spawn speed is already at its limit",
            "Перед покупкой можно увидеть точный эффект каждого уровня." to "See the exact effect of each upgrade before purchasing.",
            "ГЕРОЙ" to "HERO",
            "Твой воин становится сильнее после каждой победы над боссом." to "Your warrior grows stronger after every boss victory.",
            "АРЕНА БОССОВ" to "BOSS ARENA",
            "Сражайся с боссом, выживай и забирай награду." to "Fight the boss, survive and claim your reward.",
            "РЕИНКАРНАЦИЯ" to "REBIRTH",
            "Начни новый цикл и получи постоянное усиление." to "Start a new run and gain a permanent bonus.",
            "ПОКАЗАТЬ ТЕКУЩИЙ МЕЧ" to "SHOW CURRENT SWORD",
            "ПРЕДПРОСМОТР УЛУЧШЕНИЯ" to "PREVIEW UPGRADE",
            "СГЕНЕРИРОВАТЬ ДРУГОЙ ВАРИАНТ" to "GENERATE ANOTHER DESIGN",
            "ПОДТВЕРДИТЬ РЕИНКАРНАЦИЮ" to "CONFIRM REBIRTH",
            "ОТМЕНА · ПРОДОЛЖИТЬ ИГРУ" to "CANCEL · KEEP PLAYING",
            "РЕИНКАРНИРОВАТЬ · СБРОСИТЬ ПРОГРЕСС" to "REBIRTH · RESET RUN",
            "МАГИЧЕСКИЙ УДАР" to "ARCANE STRIKE",
            "ВЫБРАТЬ УРОВЕНЬ МЕЧА" to "CHOOSE SWORD TIER",
            "СКОРОСТЬ ПОЯВЛЕНИЯ" to "SPAWN SPEED",
            "УРОН МЕЧЕЙ" to "SWORD DAMAGE",
            "ПАССИВНЫЙ ДОХОД" to "PASSIVE INCOME",
            "ЖИВУЧЕСТЬ ГЕРОЯ" to "HERO VITALITY",
            "СИЛА ГЕРОЯ" to "HERO POWER",
            "УЛУЧШИТЬ" to "UPGRADE",
            "ЗОЛОТА" to "GOLD",
            "Недостаточно золота." to "Not enough gold.",
            "Недоступно: поле заполнено или уровень закрыт." to "Unavailable: board is full or tier is locked.",
            "МЕЧ ПЕРЕМЕЩЁН" to "SWORD MOVED",
            "МЕЧИ ПОМЕНЯНЫ МЕСТАМИ" to "SWORDS SWAPPED",
            "МЕЧ ОБЪЕДИНЁН" to "SWORDS MERGED",
            "МАСТЕРСТВО" to "MASTERY",
            "ОПЫТ ГЕРОЯ" to "HERO XP",
            "ОПЫТ" to "XP",
            "УРОВЕНЬ ГЕРОЯ" to "HERO LEVEL",
            "зол./с" to "gold/s",
            "ОЗ" to "HP",
            "БРОНЯ" to "ARMOR",
            "НАГРАДА" to "REWARD",
            "ОЧКОВ РЕИНКАРНАЦИИ" to "REBIRTH POINTS",
            "ОЧКИ РЕИНКАРНАЦИИ" to "REBIRTH POINTS",
            "НАКОПЛЕНО" to "BANKED",
            "ЗА СБРОС" to "NEXT RESET",
            "ПОЛЕ КУЗНИ" to "FORGE BOARD",
            "МАКС. УРОВЕНЬ" to "MAX TIER",
            "ПОЯВЛЕНИЕ" to "SPAWN TIER",
            "МАГАЗИН ДО" to "SHOP UP TO",
            "СЛЕД. МЕЧ ЧЕРЕЗ" to "NEXT SWORD IN"
        )

        var extra = mapOf(
            "ЛОКАЛЬНЫЙ ИИ · ПРОВЕРКА" to "LOCAL AI · CHECKING",
            "Открыть снаряжение" to "Open equipment",
            "ПОЛЕ КУЗНИ · 5 × 5" to "FORGE BOARD · 5 × 5",
            "УДАЛИТЬ ВЫБРАННЫЙ МЕЧ" to "REMOVE SELECTED SWORD",
            "Сначала осмотри меч и будущую форму. Покупка происходит только по отдельной кнопке." to "Inspect the sword and preview its next form. Purchase is made with the separate button.",
            "ТЕКУЩИЕ ХАРАКТЕРИСТИКИ" to "CURRENT ATTRIBUTES",
            "ТЕКУЩИЙ МЕЧ" to "CURRENT SWORD",
            "ПОСЛЕ УЛУЧШЕНИЯ" to "AFTER UPGRADE",
            "Так будет выглядеть меч после покупки. Очки пока не списываются." to "This is how the sword will look after purchase. No points are spent in this preview.",
            "ОБЩИЙ БОНУС" to "TOTAL BONUS",
            "СЛЕД. УРОВЕНЬ" to "NEXT TIER",
            "Интервал появления:" to "Spawn interval:",
            "Множитель урона мечей:" to "Sword damage multiplier:",
            "Каждый уровень добавляет" to "Each level adds",
            "к базовому урону мечей." to "to base sword damage.",
            "Множитель пассивного дохода:" to "Passive income multiplier:",
            "к базовому доходу." to "to base income.",
            "Максимальное здоровье:" to "Maximum health:",
            "Восстановление:" to "Regeneration:",
            "Дополнительный урон героя за удар:" to "Bonus hero damage per hit:",
            "Улучшение даёт ещё" to "Upgrade adds another",
            "СНАЧАЛА ПОБЕДИ БОССА ИЛИ ДОСТИГНИ 6-ГО УРОВНЯ МЕЧА" to "DEFEAT A BOSS OR REACH SWORD TIER 6 FIRST",
            "ГЕРОЙ ОТСТУПИЛ, НО УРОН БОССУ СОХРАНЁН" to "THE HERO RETREATED, BUT BOSS DAMAGE WAS PRESERVED",
            "ВОЗРОЖДЕНИЕ ЗАВЕРШЕНО" to "REBIRTH COMPLETE",
            "Перед покупкой можно увидеть точный эффект каждого уровня." to "Preview the exact effect of every level before buying.",
            "Сражайся с боссом, выживай и забирай награду." to "Battle the boss, survive and claim your reward.",
            "Начни новый цикл и получи постоянное усиление." to "Start a new cycle and gain a permanent power bonus.",
            "ПОКАЗАТЬ ТЕКУЩИЙ МЕЧ" to "SHOW CURRENT SWORD",
            "ПРЕДПРОСМОТР УЛУЧШЕНИЯ" to "PREVIEW UPGRADE",
            "СГЕНЕРИРОВАТЬ ДРУГОЙ ВАРИАНТ" to "GENERATE ANOTHER DESIGN",
            "ПОДТВЕРДИТЬ РЕИНКАРНАЦИЮ" to "CONFIRM REBIRTH",
            "ОТМЕНА · ПРОДОЛЖИТЬ ИГРУ" to "CANCEL · KEEP PLAYING",
            "РЕИНКАРНИРОВАТЬ · СБРОСИТЬ ПРОГРЕСС" to "REBIRTH · RESET PROGRESS",
            "МАГИЧЕСКИЙ УДАР" to "ARCANE STRIKE",
            "ВЫБРАТЬ УРОВЕНЬ МЕЧА" to "CHOOSE SWORD TIER",
            "Чаще появляются новые мечи" to "New swords appear more often",
            "Увеличивает урон всего оружия" to "Increases all sword damage",
            "Больше золота каждую секунду" to "More gold earned every second",
            "Недостаточно золота." to "Not enough gold.",
            "Недоступно: поле заполнено или уровень закрыт." to "Unavailable: the board is full or this tier is locked.",
            "МЕЧ ПЕРЕМЕЩЁН" to "SWORD MOVED",
            "МЕЧИ ПОМЕНЯНЫ МЕСТАМИ" to "SWORDS SWAPPED",
            "зол./с" to "gold/s",
            "Выбери язык интерфейса." to "Choose the interface language.",
            "Название INFINITE SWORDS 3D не переводится." to "The title INFINITE SWORDS 3D is never translated.",
            "Небольшая награда" to "A small reward",
            "Посмотри рекламу и получи +50 очков реинкарнации (OP)." to "Watch an ad and receive +50 rebirth points (OP).",
            "ПОЛЕ КУЗНИ" to "FORGE BOARD",
            "МАКС. УРОВЕНЬ" to "MAX TIER",
            "МАГАЗИН ДО" to "SHOP UP TO",
            "СЛЕД. МЕЧ ЧЕРЕЗ" to "NEXT SWORD IN",
            "АРТЕФАКТОВ ПОКА НЕТ" to "NO ARTIFACTS YET",
            "Артефактов пока нет" to "No artifacts yet",
            "Кольцо" to "Ring",
            "Щит" to "Shield",
            "Амулет" to "Amulet",
            "Шляпа" to "Hat",
            "Шлем" to "Helmet",
            "Доспех" to "Armor",
            "Сапоги" to "Boots",
            "НАДЕТО " to "EQUIPPED ",
            "ШАНС ВЫПАДЕНИЯ С БОССА" to "BOSS DROP CHANCE",
            "ОБЩИЙ ШАНС 50% · ВЕС РЕДКОСТИ: ОБЫЧНЫЙ 30 · РЕДКИЙ 15 · ЭПИЧЕСКИЙ 5 · ЛЕГЕНДАРНЫЙ 2 · МИФИЧЕСКИЙ 1" to "TOTAL DROP CHANCE 50% · RARITY WEIGHTS: COMMON 30 · RARE 15 · EPIC 5 · LEGENDARY 2 · MYTHIC 1",
            "ОТКРЫТЬ СЛОТ РЕЛИКВИИ \$slot · " to "UNLOCK RELIC SLOT \$slot · ",
            "РАЗБИТЬ\\n+" to "DISMANTLE\\n+",
            "−4% входящего урона" to "−4% incoming damage",
            "0,0025% за уровень · максимум 0,125% · лечение ограничено за удар" to "0.0025% per level · 0.125% maximum · healing capped per hit",
            "+25 к макс. ОЗ · +3 ОЗ/с" to "+25 max HP · +3 HP/sec",
            "+25 к максимальному ОЗ · +3 ОЗ/с" to "+25 max HP · +3 HP/sec",
            "+25% множителя крита" to "+25% critical damage multiplier",
            "+2% шанса крита" to "+2% critical chance",
            "+1% к урону мечей" to "+1% sword damage",
            "ХАРАКТЕРИСТИКИ ГЕРОЯ · ЗОЛОТО" to "HERO ATTRIBUTES · GOLD",
            "БЕЗДОННЫЙ РАЗЛОМ" to "ABYSSAL RIFT",
            "ЭГИДА ХРАНИТЕЛЯ" to "GUARDIAN AEGIS",
            "ТАЙНЫЙ УДАР" to "ARCANE STRIKE",
            "ВСПЛЕСК ЖИЗНИ" to "VITAL SURGE",
            "БОЕВЫЕ НАВЫКИ · ОЧКИ РЕИНКАРНАЦИИ" to "COMBAT SKILLS · REBIRTH POINTS",
            "ХАРАКТЕРИСТИКИ ГЕРОЯ · ЗОЛОТО" to "HERO ATTRIBUTES · GOLD",
            "Открывай навыки в меню героя. Перезарядка считается ходами. Победа даёт золото и опыт героя." to "Unlock skills in Hero. Cooldowns are measured in turns. Victory grants gold and hero XP.",
            "ОПЫТ ГЕРОЯ " to "HERO XP ",
            "СНАРЯЖЕНИЕ" to "EQUIPMENT",
            "РЕИНКАРНАЦИЯ" to "REBIRTH",
            "РЕГЕНЕРАЦИЯ " to "REGENERATION ",
            "КРИТ. УРОН" to "CRIT DAMAGE",
            "ШАНС КРИТА" to "CRIT CHANCE",
            "АРЕНА БОССОВ" to "BOSS ARENA",
            "БЫСТРЫЙ УДАР" to "QUICK STRIKE",
            "Каждая победа усиливает следующих боссов. У каждого боя новая форма, подземелье и случайное событие." to "Every victory strengthens the next boss. Each encounter has a new form, dungeon and random event.",
            "КРИТИЧЕСКИЙ УДАР!  " to "CRITICAL HIT!  ",
            "ТАЙНЫЙ УДАР  " to "ARCANE STRIKE  ",
            "УДАР  " to "HIT  ",
            "ЭГИДА ХРАНИТЕЛЯ АКТИВИРОВАНА" to "GUARDIAN AEGIS ACTIVATED",
            "ВСПЛЕСК ЖИЗНИ АКТИВИРОВАН" to "VITAL SURGE ACTIVATED",
            "ГЕРОЙ ОТСТУПИЛ · УРОН БОССУ " to "THE HERO RETREATS · BOSS DAMAGE ",
            "ПОБЕДА! СЛЕДУЮЩИЙ БОСС СТАНЕТ СИЛЬНЕЕ" to "VICTORY! THE NEXT BOSS WILL BE STRONGER",
            "Загружаю тестовую рекламу…" to "Loading a test ad…",
            "Тестовая реклама пока недоступна. Попробуй позже." to "The test ad is currently unavailable. Try again later.",
            "Не удалось показать рекламу. Бонус не потрачен." to "The ad could not be shown. No reward was spent.",
            "Получено +50 очков реинкарнации!" to "Received +50 rebirth points!",
            "Доход удвоен на 5 минут!" to "Income doubled for 5 minutes!",
            "Награда за следующего босса увеличена на 50%!" to "The next boss reward is increased by 50%!",
            "ЗАПАС МАНЫ · УР. \$level" to "MANA CAPACITY · LV. \$level",
            "РЕГЕНЕРАЦИЯ МАНЫ · УР. \$level" to "MANA REGEN · LV. \$level",
            "УРОВЕНЬ ГЕРОЯ" to "HERO LEVEL",
            "СИЛА ГЕРОЯ" to "HERO POWER",
            "ЖИВУЧЕСТЬ ГЕРОЯ" to "HERO VITALITY",
            "МАГАЗИН МЕЧЕЙ" to "SWORD SHOP",
            "ОРУЖЕЙНАЯ МАСТЕРСКАЯ" to "SWORD FORGE",
            "СНАРЯЖЕНИЕ · " to "EQUIPMENT · ",
            "РЕИНКАРНАЦИЯ · +" to "REBIRTH · +",
            "МАНА " to "MANA ",
            "УР. " to "TIER "
        )

        extra += mapOf(
            "РУССКИЙ" to "RUSSIAN",
            "КУЗНЯ" to "FORGE",
            "МАГАЗИН" to "SHOP",
            "АРСЕНАЛ" to "ARSENAL",
            "БОССЫ" to "BOSSES",
            "ОТКРЫТЬ СЛОТ РЕЛИКВИИ " to "UNLOCK RELIC SLOT ",
            "СЛОТ " to "SLOT ",
            " ОТКРЫТ" to " UNLOCKED",
            "ЗАПАС МАНЫ · УР. " to "MANA CAPACITY · LV. ",
            "РЕГЕНЕРАЦИЯ МАНЫ · УР. " to "MANA REGEN · LV. ",
            "ДОСТУПНО ЗОЛОТА  " to "AVAILABLE GOLD  ",
            "Недостаточно золота или нет свободной клетки." to "Not enough gold or no free cell.",
            "Все слоты реликвий заняты." to "All relic slots are full.",
            "ПРОСТАЯ КОВКА · СТАЛЬ" to "BASIC FORGED STEEL",
            "ГРУБОЕ · НЕОБРАБОТАННОЕ ЖЕЛЕЗО" to "ROUGH / UNFINISHED IRON",
            "КАЧЕСТВЕННАЯ РАБОТА КУЗНЕЦА" to "CRAFTED WEAPON",
            "МАСТЕРСКАЯ РАБОТА" to "MASTERWORK",
            "ЛЕГЕНДАРНОЕ · ФАНТАСТИЧЕСКОЕ ОРУЖИЕ" to "LEGENDARY / FANTASY",
            "ПОСМОТРЕТЬ ПОСЛЕ КОВКИ" to "PREVIEW NEXT FORGE",
            "РЕЗУЛЬТАТ СЛЕДУЮЩЕЙ КОВКИ · НЕ КУПЛЕНО" to "NEXT FORGE RESULT · NOT PURCHASED",
            "ПОКАЗАТЬ ТЕКУЩИЙ КЛИНОК" to "SHOW CURRENT DESIGN",
            "ДРУГОЙ ЭСКИЗ КЛИНКА" to "GENERATE ANOTHER SHAPE",
            "ОБЫЧНЫЙ" to "COMMON",
            "РЕДКИЙ" to "RARE",
            "ЭПИЧЕСКИЙ" to "EPIC",
            "ЛЕГЕНДАРНЫЙ" to "LEGENDARY",
            "МИФИЧЕСКИЙ" to "MYTHIC",
            "СНЯТЬ" to "UNEQUIP",
            "НАДЕТЬ" to "EQUIP",
            "СБРОШЕН" to "RESET",
            "СОХРАНЁН" to "PRESERVED",
            "Бонус рекламы босса применён: +" to "Boss ad bonus applied: +",
            "✦ ЛОКАЛЬНЫЙ ИИ · РАБОТАЕТ ОФЛАЙН" to "✦ LOCAL AI · RUNNING OFFLINE",
            "ЛОКАЛЬНЫЙ ИИ · ПЕРВАЯ ЗАГРУЗКА МОДЕЛИ" to "LOCAL AI · FIRST MODEL DOWNLOAD",
            "✦ ЛОКАЛЬНЫЙ ИИ · СОХРАНЁН ДЛЯ РАБОТЫ ОФЛАЙН" to "✦ LOCAL AI · SAVED FOR OFFLINE USE",
            "ЛОКАЛЬНЫЙ ИИ · ВСТРОЕННЫЙ ГЕНЕРАТОР" to "LOCAL AI · BUILT-IN GENERATOR"
        )
        val translations = exact + extra
        translations[source]?.let { return it }
        var result = source
        for ((ru, en) in translations.entries.sortedByDescending { it.key.length }) {
            if (ru.length > 3 && result.contains(ru)) result = result.replace(ru, en)
        }
        return result
    }

    private fun translateTree(view: View) {
        // Russian is the source language; English is fully localized by translateText().
        // Unsupported partial translations are intentionally removed rather than mixed into the UI.
        if (view is TextView && isEnglish) {
            view.text = translateText(view.text.toString())
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) translateTree(view.getChildAt(i))
        }
    }

    private fun setLanguage(code: String) {
        languageCode = code
        isEnglish = code == "en"
        languageCode = if (isEnglish) "en" else "ru"
        getSharedPreferences("save", MODE_PRIVATE).edit().putString("language", code).putBoolean("isEnglish", isEnglish).apply()
        recreate()
    }

    private fun showSettings() {
        val body = page(if (isEnglish) "LANGUAGE" else "ЯЗЫК", if (isEnglish) "Choose the interface language." else "Выбери язык интерфейса.")
        val options = arrayOf("ru" to "РУССКИЙ", "en" to "ENGLISH")
        options.forEach { option ->
            body.addView(makeButton((if (languageCode == option.first) "✓ " else "") + option.second, languageCode == option.first).apply { setOnClickListener { setLanguage(option.first) } }, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(5) })
        }
        body.addView(TextView(this).apply {
            text = if (isEnglish) "INFINITE SWORDS 3D keeps its English title in every language." else "Название INFINITE SWORDS 3D не переводится."
            textSize = 11f; setTextColor(Color.rgb(174,193,229)); gravity = Gravity.CENTER; setPadding(0,dp(12),0,dp(5))
        })
        showPage(body,0)
    }

    private fun showAdPromptDialog() {
        if (isActivityDestroyed || isFinishing || isRewardedAdShowing || adPromptDialog?.isShowing == true) return
        adPromptDialog = AlertDialog.Builder(this)
            .setTitle(if (isEnglish) "A small reward" else "Небольшая награда")
            .setMessage(if (isEnglish) "Watch a short ad and receive +50 reincarnation points (OP)." else "Посмотри рекламу и получи +50 очков реинкарнации (OP).")
            .setPositiveButton(if (isEnglish) "WATCH AD" else "ПОСМОТРЕТЬ РЕКЛАМУ") { _, _ ->
                requestAdReward("op")
            }
            .setNegativeButton(if (isEnglish) "CLOSE" else "ЗАКРЫТЬ") { dialog, _ ->
                dialog.dismiss()
            }
            .setOnCancelListener { adPromptDialog = null }
            .create()
            .also { dialog ->
                dialog.setOnDismissListener { adPromptDialog = null }
                dialog.show()
            }
    }


    private fun makeButton(label: String, primary: Boolean): Button = Button(this).apply {
        text = translateText(label); textSize = 12f; isAllCaps = false; setTextColor(Color.WHITE)
        background = GradientDrawable(
            if (primary) GradientDrawable.Orientation.LEFT_RIGHT else GradientDrawable.Orientation.TOP_BOTTOM,
            if (primary) intArrayOf(Color.rgb(89, 66, 225), Color.rgb(23, 147, 220))
            else intArrayOf(Color.rgb(31, 43, 79), Color.rgb(20, 29, 57))
        ).apply { cornerRadius = dp(16).toFloat(); if (!primary) setStroke(dp(1), Color.rgb(70, 91, 150)) }
    }

    private fun highestLevel(): Int = board.maxOrNull()?.coerceAtLeast(1) ?: 1
    private fun xpForNextLevel(): Long = 250L + (heroLevel - 1L) * 100L
    private fun xpProgress(): Int = ((heroXp.toDouble() / xpForNextLevel().toDouble()) * 1000.0).toInt().coerceIn(0, 1000)
    private fun heroMaxHp(): Int = 100 + heroVitalityLevel * 25 + (heroLevel - 1) * 10
    private fun heroHpRegenPerSecond(): Double = 1.0 + heroVitalityLevel * 3.0

    private fun awardBossExperience(bossIndex: Int) {
        val stage = bossIndex.toLong().coerceAtLeast(0L)
        val earned = (45L + stage * 35L + stage * stage * 3L).coerceAtMost(1_000_000_000L)
        heroXp = (heroXp + earned).coerceAtMost(Long.MAX_VALUE / 2L)
        var levelsGained = 0
        while (heroXp >= xpForNextLevel()) {
            heroXp -= xpForNextLevel()
            heroLevel = (heroLevel + 1).coerceAtMost(1_000_000)
            levelsGained++
        }
        if (levelsGained > 0) {
            heroHp = heroMaxHp()
            Unit
        } else {
            Unit
        }
    }
    private fun swordCount(): Int = board.count { it > 0 }
    // Mastery belongs only to its exact sword tier; it never cascades to higher tiers.
    private fun masteryRanks(tier: Int): Int =
        swordEnhancements[tier.coerceIn(1, maxSwordTier)]

    private fun passiveIncome(): Double {
        // 2.25x tier growth guarantees a merge beats two parent swords; mastery stays tier-specific.
        val base = board.filter { it > 0 }.sumOf { tier ->
            .2 * 2.25.pow((tier - 1).coerceAtMost(999).toDouble()) *
                (1.0 + masteryRanks(tier) * .08)
        }
        val adMultiplier = if (System.currentTimeMillis() < adIncomeBoostUntil) 2.0 else 1.0
        return base * (1.0 + incomeLevel * .15) * reincarnationMultiplier * adMultiplier
    }
    private fun totalDamageValue(): Double {
        val base = board.filter { it > 0 }.sumOf { tier ->
            2.0.pow((tier.coerceAtMost(maxSwordTier) - 1).coerceAtLeast(0)) *
                (1.0 + masteryRanks(tier) * .12)
        }
        val runDamage = base * (1.0 + damageLevel * .18) * reincarnationMultiplier
        val value = runDamage * (1.0 + heroPowerLevel * .01) + (heroLevel - 1) * 2.0
        return if (value.isFinite()) value.coerceIn(1.0, 1.0e280) else 1.0e280
    }

    private fun totalDamage(): Int =
        totalDamageValue().coerceAtMost(Int.MAX_VALUE.toDouble()).roundToInt().coerceAtLeast(1)

    private fun spawnIntervalMs(): Long = (30000L * .88.pow(speedLevel)).toLong().coerceAtLeast(9000L)
    private fun shopMaxLevel(): Int = (highestLevel() - 2).coerceIn(0, maxSwordTier)
    // Higher tiers cost more per unit of income, so merging remains worthwhile.
    private fun swordCost(level: Int): Long {
        val safeLevel = level.coerceIn(1, shopPurchaseCounts.lastIndex)
        val baseCost = 20.0 * 2.55.pow((safeLevel - 1).coerceAtMost(999))
        val repeatMultiplier = 1.12.pow(shopPurchaseCounts[safeLevel].coerceIn(0, 1000).toDouble())
        return (baseCost * repeatMultiplier).coerceAtMost(9_000_000_000_000_000.0).roundToLong()
    }

    private fun onCellTap(index: Int) {
        if (selected < 0) {
            if (board[index] > 0) selected = index
        } else if (selected == index) {
            selected = -1
        } else {
            moveSword(selected, index)
            selected = -1
        }
        refreshUi()
        saveGame()
    }

    private fun onCellDrop(source: Int, destination: Int) {
        if (source !in board.indices || destination !in board.indices || source == destination) return
        if (board[source] <= 0) return
        moveSword(source, destination)
        selected = -1
        refreshUi()
        saveGame()
    }

    private fun moveSword(source: Int, destination: Int) {
        val movingTier = board[source]
        if (movingTier <= 0) return
        val targetTier = board[destination]
        when {
            targetTier == 0 -> {
                playSound("move")
                board[destination] = movingTier
                board[source] = 0
                animateCell(destination)
                Unit
            }
            targetTier == movingTier && movingTier >= maxSwordTier -> {
                Unit
            }
            targetTier == movingTier -> {
                playSound("merge")
                board[destination] = movingTier + 1
                board[source] = 0
                animateCell(destination)
                coins += 3.0 * (movingTier + 1)
                Unit
            }
            else -> {
                playSound("move")
                board[source] = targetTier
                board[destination] = movingTier
                animateCell(source)
                animateCell(destination)
                Unit
            }
        }
        refreshUi()
        saveGame()
    }

    private fun animateCell(index: Int) {
        if (!::boardCells.isInitialized) return
        val cell = boardCells[index]
        cell.animate().cancel(); cell.scaleX = .55f; cell.scaleY = .55f; cell.alpha = .25f; cell.rotation = -18f
        cell.animate().scaleX(1f).scaleY(1f).alpha(1f).rotation(0f).setDuration(420).start()
    }

    private fun spawnSword() {
        val empty = board.indices.filter { board[it] == 0 }
        if (empty.isEmpty()) return
        // New swords spawn five tiers below the current maximum, never below tier 1.
        val spawnTier = (highestLevel() - 5).coerceIn(1, maxSwordTier)
        board[empty.random()] = spawnTier
    }

    private fun refreshUi() {
        if (!::goldStat.isInitialized) return
        goldStat.text = (if (isEnglish) "◆ GOLD  " else "◆ ЗОЛОТО  ") + compactNumber(coins)
        val incomePerSecond = passiveIncome()
        val incomeText = formatIncomeRate(incomePerSecond)
        incomeStat.text = if (isEnglish) "◆ +$incomeText/sec" else "◆ +$incomeText/сек"
        resourceStat.text = (if (isEnglish) "SWORDS " else "МЕЧИ ") + swordCount() + "/25"
        progressStat.text = "×" + "%.2f".format(reincarnationMultiplier) + "   " + (if (isEnglish) "RP " else "ОР ") + compactNumber(reincarnationPoints.toDouble())
        heroStats.text = if (isEnglish) "HERO · LV. $heroLevel · ${heroHp}/${heroMaxHp()} HP" else "ГЕРОЙ · УР. $heroLevel · ${heroHp}/${heroMaxHp()} ОЗ"
        heroXpText.text = if (isEnglish) "XP $heroXp / ${xpForNextLevel()} · NEXT LEVEL: +10 HP / +2 DAMAGE" else "ОПЫТ $heroXp / ${xpForNextLevel()} · СЛЕД. УРОВЕНЬ: +10 ОЗ / +2 УРОНА"
        heroXpBar.max = 1000; heroXpBar.progress = xpProgress()
        heroHpBar.max = heroMaxHp(); heroHpBar.progress = heroHp
        heroView.setHealth(heroHp.toFloat() / heroMaxHp())
        info.text = if (isEnglish) "TIER ${highestLevel()} · NEXT SWORD ${max(0L, (spawnIntervalMs() - spawnElapsed) / 1000)}s · SHOP ${shopMaxLevel()}" else "УР. ${highestLevel()} · НОВЫЙ МЕЧ ЧЕРЕЗ ${max(0L, (spawnIntervalMs() - spawnElapsed) / 1000)}с · МАГАЗИН ДО ${shopMaxLevel()}"
        for (i in board.indices) {
            val tier = board[i]
            val cell = boardCells[i]
            cell.setSword(tier, i == selected, if (tier > 0) swordEnhancements[tier.coerceAtMost(maxSwordTier)] else 0, i * 7919 + tier * 104729)
        }
        refreshHeroPageUi()
        refreshBossPageUi()
        if (isEnglish && ::forgeScreen.isInitialized) translateTree(forgeScreen)
    }

    private fun refreshHeroPageUi() {
        heroPagePortrait?.setHealth(heroHp.toFloat() / heroMaxHp())
        heroPageStatsView?.text = (if (isEnglish) "LEVEL " else "УРОВЕНЬ ") + heroLevel +
            "     " + heroHp + " / " + heroMaxHp() + (if (isEnglish) " HP" else " ОЗ")
        heroPageXpTextView?.text = (if (isEnglish) "HERO XP  " else "ОПЫТ ГЕРОЯ  ") + heroXp + " / " + xpForNextLevel()
        heroPageXpBar?.max = 1000
        heroPageXpBar?.progress = xpProgress()
        heroPageManaTextView?.text = (if (isEnglish) "MANA" else "МАНА") + " · " + mana.toInt() + " / " + maxMana().toInt()
        heroPageManaBar?.max = maxMana().toInt().coerceAtLeast(1)
        heroPageManaBar?.progress = mana.toInt()
    }

    private fun bossHealthProgress(current: Double, maximum: Double): Int {
        if (!maximum.isFinite() || maximum <= 0.0) return 0
        return ((current.coerceAtLeast(0.0) / maximum).coerceIn(0.0, 1.0) * 1000.0).roundToInt()
    }

    private fun refreshBossPageUi() {
        if (activeTab != 4) return
        val boss = currentBoss()
        if (bossVisualEncounter != bossWins) {
            bossVisualEncounter = bossWins
            bossView?.setBoss(boss.design.seed, boss.design.archetype, boss.design.biome)
            bossPageNameView?.text = (if (isEnglish) "ENCOUNTER " else "БОЙ ") +
                (bossWins + 1) + " · " + (if (isEnglish) boss.design.nameEn else boss.design.nameRu)
            val dungeon = if (isEnglish) boss.design.dungeonEn else boss.design.dungeonRu
            val eventName = if (isEnglish) boss.design.eventEn else boss.design.eventRu
            val eventDescription = if (isEnglish) boss.design.eventDescriptionEn else boss.design.eventDescriptionRu
            bossPageEventView?.text = dungeon + "  ·  " + eventName + "\n" + eventDescription
            bossPageCombatFeedbackView?.text = ""
        }

        val rewardMultiplier = if (adBossRewardBoostPending) 1.5 else 1.0
        bossPageHpBar?.let {
            it.max = 1000
            it.progress = bossHealthProgress(bossHpLeft, boss.hp)
        }
        bossPageHpTextView?.text = compactNumber(bossHpLeft) + " / " + compactNumber(boss.hp) +
            (if (isEnglish) " HP" else " ОЗ") + " · " +
            (if (isEnglish) "ARMOR " else "БРОНЯ ") + compactNumber(boss.armor) + " · " +
            (if (isEnglish) "REWARD " else "НАГРАДА ") +
            compactNumber(boss.reward * boss.design.rewardMultiplier * reincarnationMultiplier * rewardMultiplier) +
            (if (adBossRewardBoostPending) " (+50%)" else "")
        bossPageStatusView?.text = (if (isEnglish) "HERO " else "ГЕРОЙ ") + heroLevel +
            " · " + (if (isEnglish) "HP " else "ОЗ ") + heroHp + "/" + heroMaxHp() +
            "\n" + (if (isEnglish) "MANA " else "МАНА ") + mana.toInt() + "/" + maxMana().toInt() +
            " · " + (if (isEnglish) "STRIKE " else "УРОН ") +
            compactNumber((totalDamageValue() - boss.armor).coerceAtLeast(1.0)) +
            " · " + (if (isEnglish) "SKILLS " else "НАВЫКИ ") +
            heroSkillStrike + "/" + heroSkillShield + "/" + heroSkillHeal
        bossPageQuickButton?.let {
            it.isEnabled = bossHpLeft > 0.0
            it.alpha = if (it.isEnabled) 1f else .42f
        }
        bossPageStrikeButton?.let {
            it.isEnabled = bossHpLeft > 0.0 && heroSkillStrike > 0 && strikeCooldown == 0 && mana >= strikeManaCost()
            it.alpha = if (it.isEnabled) 1f else .42f
            it.text = (if (isEnglish) "✦ ARCANE STRIKE · 25 MANA" else "✦ ТАЙНЫЙ УДАР · 25 МАНЫ") +
                if (strikeCooldown > 0) (if (isEnglish) " · CD " else " · ОТКАТ ") + strikeCooldown else ""
        }
        bossPageShieldButton?.let {
            it.isEnabled = bossHpLeft > 0.0 && heroSkillShield > 0 && shieldCooldown == 0 && mana >= shieldManaCost()
            it.alpha = if (it.isEnabled) 1f else .42f
            it.text = (if (isEnglish) "◈ GUARDIAN AEGIS · 20 MANA" else "◈ ЭГИДА ХРАНИТЕЛЯ · 20 МАНЫ") +
                if (shieldCooldown > 0) (if (isEnglish) " · CD " else " · ОТКАТ ") + shieldCooldown else ""
        }
        bossPageHealButton?.let {
            it.isEnabled = bossHpLeft > 0.0 && heroSkillHeal > 0 && healCooldown == 0 && mana >= healManaCost()
            it.alpha = if (it.isEnabled) 1f else .42f
            it.text = (if (isEnglish) "♥ VITAL SURGE · 30 MANA" else "♥ ВСПЛЕСК ЖИЗНИ · 30 МАНЫ") +
                if (healCooldown > 0) (if (isEnglish) " · CD " else " · ОТКАТ ") + healCooldown else ""
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun page(title: String, subtitle: String): LinearLayout {
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(if (resources.configuration.screenWidthDp < 360) 12 else 18), dp(if (resources.configuration.screenHeightDp < 700) 10 else 18), dp(if (resources.configuration.screenWidthDp < 360) 12 else 18), dp(12))
            setBackgroundColor(Color.rgb(9, 12, 29))
        }
        body.addView(TextView(this).apply {
            text = translateText(title)
            textSize = if (resources.configuration.screenWidthDp < 360) 20f else 23f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(6))
        })
        return body
    }

    private fun screenWithDock(content: View, selectedTab: Int): LinearLayout {
        val dockHeight = when {
            resources.configuration.screenHeightDp < 650 -> 64
            resources.configuration.screenHeightDp < 720 -> 72
            else -> 82
        }
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 11, 25))
            setOnApplyWindowInsetsListener { view, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars())
                    view.setPadding(0, bars.top, 0, bars.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    view.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
                }
                insets
            }
        }
        shell.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(3), dp(4), dp(3))
            setBackgroundColor(Color.rgb(12, 19, 38))
        }
        val labels = when (languageCode) {
            "es" -> arrayOf("FORJA", "TIENDA", "ESPADAS", "HÉROE", "JEFES")
            "de" -> arrayOf("SCHMIEDE", "SHOP", "KLINGEN", "HELD", "BOSSE")
            else -> if (isEnglish) arrayOf("FORGE", "SHOP", "BLADES", "HERO", "BOSSES") else arrayOf("КУЗНЯ", "МАГАЗИН", "АРСЕНАЛ", "ГЕРОЙ", "БОССЫ")
        }
        for (index in labels.indices) {
            dock.addView(GameNavItemView(this, index, labels[index], index == selectedTab) {
                when (index) {
                    0 -> showForgeScreen()
                    1 -> showShop()
                    2 -> showArsenal()
                    3 -> showHero()
                    4 -> showBoss()
                }
            }, LinearLayout.LayoutParams(0, dp(dockHeight - 10), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        shell.addView(dock, LinearLayout.LayoutParams(-1, dp(dockHeight)))
        return shell
    }

    private fun showForgeScreen() {
        if (!::forgeScreen.isInitialized) return
        activeTab = 0
        clearPageViewReferences()
        arsenalPreviewView?.onPause()
        arsenalPreviewView = null
        setContentView(forgeScreen)
        refreshUi()
    }

    private fun clearPageViewReferences() {
        heroPagePortrait = null
        heroPageStatsView = null
        heroPageXpTextView = null
        heroPageXpBar = null
        heroPageManaTextView = null
        heroPageManaBar = null
        bossPageStatusView = null
        bossPageNameView = null
        bossPageEventView = null
        bossPageCombatFeedbackView = null
        bossPageHpBar = null
        bossPageHpTextView = null
        bossPageQuickButton = null
        bossPageStrikeButton = null
        bossPageShieldButton = null
        bossPageHealButton = null
        bossVisualEncounter = -1
        bossView = null
    }

    private fun showPage(body: LinearLayout, selectedTab: Int = 0) {
        activeTab = selectedTab
        if (selectedTab != 3 && selectedTab != 4) clearPageViewReferences()
        if (selectedTab != 2) {
            arsenalPreviewView?.onPause()
            arsenalPreviewView = null
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(body)
        }
        pageScrollView = scroll
        translateTree(body)
        setContentView(screenWithDock(scroll, selectedTab))
    }

    private fun showShop() {
        val cap = shopMaxLevel()
        val body = page("МАГАЗИН МЕЧЕЙ", "")
        val goldLabel = TextView(this).apply {
            text = (if (isEnglish) "AVAILABLE GOLD  " else "ДОСТУПНО ЗОЛОТА  ") + compactNumber(coins)
            textSize = 12f; setTextColor(Color.rgb(118,207,255)); gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(8))
        }
        body.addView(goldLabel, LinearLayout.LayoutParams(-1, dp(30)))
        if (cap < 1) body.addView(TextView(this).apply {
            text = "Достигни 3-го уровня меча, чтобы открыть магазин."
            textSize = 13f; setTextColor(Color.WHITE)
        })
        val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
        if (cap > 0) for (level in 1..cap) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(5),dp(5),dp(5),dp(5))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(17,27,54))
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1),Color.rgb(38,58,91))
                }
            }
            card.addView(TextView(this).apply {
                text = (if (isEnglish) "TIER " else "УР. ") + level
                textSize = 13f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            })
            val price = TextView(this).apply {
                text = compactNumber(swordCost(level).toDouble()) + (if (isEnglish) " GOLD" else " ЗОЛ.")
                textSize = 10f; setTextColor(Color.rgb(118,207,255)); gravity = Gravity.CENTER
            }
            card.addView(price)
            card.setOnClickListener {
                if (buySword(level)) {
                    // Update only this card and the gold counter; keep scroll and page state intact.
                    price.text = compactNumber(swordCost(level).toDouble()) + (if (isEnglish) " GOLD" else " ЗОЛ.")
                    goldLabel.text = (if (isEnglish) "AVAILABLE GOLD  " else "ДОСТУПНО ЗОЛОТА  ") + compactNumber(coins)
                    card.animate().alpha(.88f).setDuration(75).withEndAction {
                        card.animate().alpha(1f).setDuration(110).start()
                    }.start()
                } else {
                    Toast.makeText(this, if (isEnglish) "Not enough gold or no free cell." else "Недостаточно золота или нет свободной клетки.", Toast.LENGTH_SHORT).show()
                }
            }
            grid.addView(card,GridLayout.LayoutParams().apply {
                width=0; height=dp(62); columnSpec=GridLayout.spec((level-1)%2,1f)
                rowSpec=GridLayout.spec((level-1)/2); setMargins(dp(3),dp(3),dp(3),dp(3))
            })
        }
        body.addView(grid,LinearLayout.LayoutParams(-1,-2))
        body.addView(makeButton("УЛУЧШЕНИЯ ИГРОВЫХ СИСТЕМ",false).apply {
            setOnClickListener { showUpgrades() }
        },LinearLayout.LayoutParams(-1,dp(42)).apply { topMargin=dp(8) })
        showPage(body,1)
    }

    private fun buySword(level: Int): Boolean {
        if (level > shopMaxLevel() || board.none { it == 0 }) return false
        val cost = swordCost(level)
        if (coins < cost.toDouble()) return false
        coins -= cost.toDouble()
        val safeLevel = level.coerceIn(1, shopPurchaseCounts.lastIndex)
        shopPurchaseCounts[safeLevel] = (shopPurchaseCounts[safeLevel] + 1).coerceAtMost(1_000_000)
        playSound("buy")
        val empty = board.indices.filter { board[it] == 0 }
        board[empty.random()] = level
        refreshUi()
        saveGame()
        return true
    }


    private fun upgradeDescription(index: Int): String {
        if (isEnglish) return when (index) {
            0 -> {
                val current = spawnIntervalMs() / 1000.0
                val next = (30000.0 * .88.pow(speedLevel + 1)).coerceAtLeast(9000.0) / 1000.0
                if (current <= 9.0) "Spawn speed is at its limit: one sword every 9 seconds."
                else "Spawn interval: " + "%.1f".format(current) + " sec → " + "%.1f".format(next) +
                    " sec (−" + "%.1f".format(current-next) + " sec; −" + "%.1f".format((current-next)/current*100) + "%)."
            }
            1 -> "Sword damage multiplier: ×" + "%.2f".format(1.0 + damageLevel * .18) +
                " → ×" + "%.2f".format(1.0 + (damageLevel + 1) * .18) + ". Each level adds 18% base sword damage."
            2 -> "Passive income multiplier: ×" + "%.2f".format(1.0 + incomeLevel * .15) +
                " → ×" + "%.2f".format(1.0 + (incomeLevel + 1) * .15) + ". Each level adds 15% base income."
            3 -> "Maximum health: " + heroMaxHp() + " → " + (heroMaxHp() + 25) +
                " HP. Regeneration: +3 HP/sec per level."
            else -> "Hero power: +" + heroPowerLevel + "% → +" + (heroPowerLevel + 1) + "% sword damage."
        }
        return when (index) {
            0 -> {
                val current = spawnIntervalMs() / 1000.0
                val next = (30000.0 * .88.pow(speedLevel + 1)).coerceAtLeast(9000.0) / 1000.0
                if (current <= 9.0) "Скорость уже достигла предела: меч появляется каждые 9 секунд."
                else "Интервал появления: " + "%.1f".format(current) + " с → " + "%.1f".format(next) +
                    " с (−" + "%.1f".format(current-next) + " с; −" + "%.1f".format((current-next)/current*100) + "%)."
            }
            1 -> "Множитель урона мечей: ×" + "%.2f".format(1.0 + damageLevel * .18) + " → ×" +
                "%.2f".format(1.0 + (damageLevel + 1) * .18) + ". Каждый уровень добавляет 18% к базовому урону."
            2 -> "Множитель пассивного дохода: ×" + "%.2f".format(1.0 + incomeLevel * .15) + " → ×" +
                "%.2f".format(1.0 + (incomeLevel + 1) * .15) + ". Каждый уровень добавляет 15% к базовому доходу."
            3 -> "Максимальное здоровье: " + heroMaxHp() + " → " + (heroMaxHp() + 25) +
                " ОЗ. Регенерация: +3 ОЗ/с за уровень."
            else -> "Сила героя: +" + heroPowerLevel + "% → +" + (heroPowerLevel + 1) + "% к урону мечей."
        }
    }

    private fun showUpgrades() {
        val body = page("УЛУЧШЕНИЯ", "")
        val names = arrayOf("СКОРОСТЬ ПОЯВЛЕНИЯ", "УРОН МЕЧЕЙ", "ПАССИВНЫЙ ДОХОД")
        val shortInfo = arrayOf("Чаще появляются новые мечи", "Увеличивает урон всего оружия", "Больше золота каждую секунду")
        for (index in names.indices) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(11), dp(7), dp(8), dp(7))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(17,27,54)); cornerRadius = dp(13).toFloat()
                    setStroke(dp(1),Color.rgb(38,58,91))
                }
            }
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val nameView = TextView(this).apply {
                text = translateText(names[index]); textSize = 12f
                setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            }
            val levelView = TextView(this).apply {
                textSize = 10f; setTextColor(Color.rgb(158,181,220)); maxLines = 2
            }
            val descriptionView = TextView(this).apply {
                textSize = 9f; setTextColor(Color.rgb(118,207,255)); maxLines = 2
            }
            details.addView(nameView); details.addView(levelView); details.addView(descriptionView)
            card.addView(details,LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd=dp(7) })
            val button = makeButton("",index == 1).apply { textSize=10f }
            fun updateCard() {
                val level = when(index) { 0 -> speedLevel; 1 -> damageLevel; else -> incomeLevel }
                val capped = index == 0 && spawnIntervalMs() <= 9000L
                val cost = upgradeCost(level,index+1)
                levelView.text = translateText("УР. " + level + "  ·  " + shortInfo[index])
                descriptionView.text = upgradeDescription(index)
                button.text = if(capped) "MAX" else compactNumber(cost.toDouble()) + (if(isEnglish) " GOLD" else " ЗОЛ.")
                button.isEnabled = !capped
                button.alpha = if(capped) .45f else 1f
            }
            updateCard()
            button.setOnClickListener {
                if (buyUpgrade(index)) {
                    updateCard()
                    refreshUi()
                    saveGame()
                } else {
                    Toast.makeText(this, if(isEnglish) "Not enough gold." else "Недостаточно золота.", Toast.LENGTH_SHORT).show()
                }
            }
            card.addView(button,LinearLayout.LayoutParams(dp(104),dp(43)))
            body.addView(card,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(5) })
        }
        showPage(body,1)
    }


    private fun swordMasteryStats(tier: Int): Pair<Double, Double> {
        val mastery = masteryRanks(tier)
        val income = .2 * 2.25.pow((tier - 1).coerceAtMost(999).toDouble()) *
            (1.0 + mastery * .06) * (1.0 + incomeLevel * .15) * reincarnationMultiplier
        val damage = tier.coerceAtMost(maxSwordTier).toDouble().pow(1.45) *
            (1.0 + mastery * .09) * (1.0 + damageLevel * .18) * reincarnationMultiplier
        return income to damage
    }

    private fun swordMasteryPreviewText(tier: Int): String {
        val (incomeNow, damageNow) = swordMasteryStats(tier)
        val mastery = masteryRanks(tier)
        val incomeNext = .2 * 2.25.pow((tier - 1).coerceAtMost(999).toDouble()) *
            (1.0 + (mastery + 1) * .06) * (1.0 + incomeLevel * .15) * reincarnationMultiplier
        val damageNext = tier.coerceAtMost(maxSwordTier).toDouble().pow(1.45) *
            (1.0 + (mastery + 1) * .09) * (1.0 + damageLevel * .18) * reincarnationMultiplier
        return if (isEnglish) {
            "INCOME: " + "%.2f".format(incomeNow) + " → " + "%.2f".format(incomeNext) +
                " gold/sec (+6%).\nSWORD DAMAGE: " + "%.1f".format(damageNow) + " → " +
                "%.1f".format(damageNext) + " per hit (+9%)."
        } else {
            "ДОХОД: " + "%.2f".format(incomeNow) + " → " + "%.2f".format(incomeNext) +
                " зол./с (+6%).\nУРOН МЕЧА: " + "%.1f".format(damageNow) + " → " +
                "%.1f".format(damageNext) + " за удар (+9%)."
        }
    }

    private fun showArsenal() {
        arsenalPreviewView?.onPause()
        arsenalPreviewView = null
        clearPageViewReferences()
        val body = page(if (isEnglish) "WEAPON WORKSHOP" else "ОРУЖЕЙНАЯ МАСТЕРСКАЯ", "")
        val pointsLabel = TextView(this).apply {
            text = (if (isEnglish) "REBIRTH POINTS  " else "ОЧКИ РЕИНКАРНАЦИИ  ") +
                reincarnationPoints + "     ·     ×" + "%.2f".format(reincarnationMultiplier)
            textSize = 12f
            setTextColor(Color.rgb(118, 207, 255))
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(7))
        }
        body.addView(pointsLabel)
        body.addView(TextView(this).apply {
            text = if (isEnglish) "CHOOSE A WEAPON TIER" else "ВЫБЕРИ УРОВЕНЬ ОРУЖИЯ"
            textSize = 12f
            setTextColor(Color.rgb(190, 204, 230))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(5), 0, dp(5))
        })
        val tierScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
        }
        val tierRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (tier in 1..highestLevel().coerceIn(1, maxSwordTier)) {
            val button = makeButton(
                (if (isEnglish) "TIER " else "УР. ") + tier,
                tier == selectedSwordTier
            ).apply {
                textSize = 10f
                setOnClickListener {
                    selectedSwordTier = tier
                    previewUpgrade = false
                    previewSeed = 104729 + tier * 7919
                    showArsenal()
                }
            }
            tierRow.addView(button, LinearLayout.LayoutParams(dp(76), dp(38)).apply {
                marginEnd = dp(6)
            })
        }
        tierScroll.addView(tierRow)
        body.addView(tierScroll, LinearLayout.LayoutParams(-1, dp(42)))

        val preview = Sword3DView(this) { selectedSwordTier }
        arsenalPreviewView = preview
        localSwordAi?.let { preview.setAiModel(it) }
        var currentRank = swordEnhancements[selectedSwordTier]
        preview.setDesignParameters(currentRank + if (previewUpgrade) 1 else 0, previewSeed)
        val visualStage = (selectedSwordTier + currentRank / 3).coerceIn(1, 1000)
        val previewFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 31, 55), Color.rgb(10, 15, 31))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(49, 68, 96))
            }
        }
        fun stageName(rank: Int): String = when ((selectedSwordTier + rank / 3).coerceIn(1, 1000)) {
            in 1..3 -> if (isEnglish) "ROUGH / UNFINISHED IRON" else "ГРУБОЕ · НЕОБРАБОТАННОЕ ЖЕЛЕЗО"
            in 4..7 -> if (isEnglish) "BASIC FORGED STEEL" else "ПРОСТАЯ КОВКА · СТАЛЬ"
            in 8..14 -> if (isEnglish) "CRAFTED WEAPON" else "КАЧЕСТВЕННАЯ РАБОТА КУЗНЕЦА"
            in 15..20 -> if (isEnglish) "MASTERWORK" else "МАСТЕРСКАЯ РАБОТА"
            else -> if (isEnglish) "LEGENDARY / FANTASY" else "ЛЕГЕНДАРНОЕ · ФАНТАСТИЧЕСКОЕ ОРУЖИЕ"
        }
        val stage = stageName(currentRank)
        val stageLabel = TextView(this).apply {
            text = stage
            textSize = 10f
            setTextColor(Color.rgb(190, 204, 230))
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(2), 0, dp(2))
        }
        previewFrame.addView(stageLabel)
        previewFrame.addView(preview, LinearLayout.LayoutParams(-1, dp(208)))
        body.addView(previewFrame, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(6)
        })

        val statsText = TextView(this).apply {
            text = (if (isEnglish) "TIER " else "УРОВЕНЬ ") + selectedSwordTier +
                "  ·  " + (if (isEnglish) "MASTERY " else "МАСТЕРСТВО ") + currentRank +
                "\n" + swordMasteryPreviewText(selectedSwordTier)
            textSize = 12f
            setTextColor(Color.rgb(210, 220, 239))
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(8), dp(9), dp(8), dp(7))
        }
        body.addView(statsText)

        val previewButton = makeButton(
            if (isEnglish) "PREVIEW NEXT FORGE" else "ПОСМОТРЕТЬ ПОСЛЕ КОВКИ", false
        ).apply {
            setOnClickListener {
                previewUpgrade = !previewUpgrade
                val shownRank = currentRank + if (previewUpgrade) 1 else 0
                preview.setDesignParameters(shownRank, previewSeed)
                stageLabel.text = if (previewUpgrade) {
                    if (isEnglish) "NEXT FORGE RESULT · NOT PURCHASED" else "РЕЗУЛЬТАТ СЛЕДУЮЩЕЙ КОВКИ · НЕ КУПЛЕНО"
                } else stage
                statsText.text = if (previewUpgrade) {
                    (if (isEnglish) "AFTER UPGRADE · MASTERY " else "ПОСЛЕ УЛУЧШЕНИЯ · МАСТЕРСТВО ") +
                        shownRank + "\n" + swordMasteryPreviewText(selectedSwordTier)
                } else {
                    (if (isEnglish) "TIER " else "УРОВЕНЬ ") + selectedSwordTier +
                        "  ·  " + (if (isEnglish) "MASTERY " else "МАСТЕРСТВО ") + currentRank +
                        "\n" + swordMasteryPreviewText(selectedSwordTier)
                }
                text = if (previewUpgrade) {
                    if (isEnglish) "SHOW CURRENT DESIGN" else "ПОКАЗАТЬ ТЕКУЩИЙ КЛИНОК"
                } else {
                    if (isEnglish) "PREVIEW NEXT FORGE" else "ПОСМОТРЕТЬ ПОСЛЕ КОВКИ"
                }
            }
        }
        body.addView(previewButton, LinearLayout.LayoutParams(-1, dp(46)).apply {
            topMargin = dp(4)
        })

        body.addView(makeButton(
            if (isEnglish) "GENERATE ANOTHER SHAPE" else "ДРУГОЙ ЭСКИЗ КЛИНКА", false
        ).apply {
            setOnClickListener {
                previewSeed += 7919
                preview.setDesignParameters(currentRank + if (previewUpgrade) 1 else 0, previewSeed)
                Unit
            }
        }, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(6) })

        val forgeButton = makeButton("", true)
        fun updateForgeButton() {
            val cost = currentRank + 1
            forgeButton.text = (if (isEnglish) "FORGE UPGRADE · " else "УЛУЧШИТЬ В КУЗНИЦЕ · ") +
                cost + (if (isEnglish) " RP" else " ОР")
            forgeButton.isEnabled = reincarnationPoints >= cost
            forgeButton.alpha = if (forgeButton.isEnabled) 1f else .45f
        }
        updateForgeButton()
        forgeButton.setOnClickListener {
            val cost = currentRank + 1
            if (reincarnationPoints < cost) return@setOnClickListener
            reincarnationPoints -= cost
            swordEnhancements[selectedSwordTier]++
            currentRank = swordEnhancements[selectedSwordTier]
            previewUpgrade = false
            preview.setDesignParameters(currentRank, previewSeed)
            stageLabel.text = stageName(currentRank)
            statsText.text = (if (isEnglish) "TIER " else "УРОВЕНЬ ") + selectedSwordTier +
                "  ·  " + (if (isEnglish) "MASTERY " else "МАСТЕРСТВО ") + currentRank +
                "\n" + swordMasteryPreviewText(selectedSwordTier)
            previewButton.text = if (isEnglish) "PREVIEW NEXT FORGE" else "ПОСМОТРЕТЬ ПОСЛЕ КОВКИ"
            pointsLabel.text = (if (isEnglish) "REBIRTH POINTS  " else "ОЧКИ РЕИНКАРНАЦИИ  ") +
                reincarnationPoints + "     ·     ×" + "%.2f".format(reincarnationMultiplier)
            updateForgeButton()
            saveGame()
            refreshUi()
        }
        body.addView(forgeButton, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8) })

        body.addView(TextView(this).apply {
            text = if (isEnglish)
                "VISUAL PROGRESSION\nTiers 1–3: rough iron. 4–7: simple forged steel. 8–14: crafted blades. 15–20: masterwork. 21+: fantasy relics.\n\nEach forge rank improves income and damage. Preview never spends points."
            else
                "ЭТАПЫ ВНЕШНЕГО ВИДА\n1–3: грубое железо. 4–7: простая сталь. 8–14: качественные клинки. 15–20: мастерская работа. 21+: фантастические реликвии.\n\nКаждый ранг ковки усиливает доход и урон. Предпросмотр не тратит очки."
            textSize = 11f
            setTextColor(Color.rgb(147, 168, 205))
            setPadding(dp(8), dp(10), dp(8), dp(12))
            gravity = Gravity.CENTER
        })
        showPage(body, 2)
    }

    private fun upgradeCost(level: Int, kind: Int): Long {
        val base = when (kind) { 1 -> 150; 2 -> 180; 3 -> 140; 4 -> 165; else -> 195 }
        return (base * (level + 1.0).pow(2.0) * 1.12.pow(level.toDouble()))
            .coerceAtMost(9_000_000_000_000_000.0).roundToLong()
    }

    private fun buyUpgrade(kind: Int): Boolean {
        val level = when (kind) { 0 -> speedLevel; 1 -> damageLevel; 2 -> incomeLevel; 3 -> heroVitalityLevel; else -> heroPowerLevel }
        if (kind == 0 && spawnIntervalMs() <= 9000L) return false
        val cost = upgradeCost(level, kind + 1)
        if (coins < cost.toDouble()) return false
        coins -= cost.toDouble()
        when (kind) { 0 -> speedLevel++; 1 -> damageLevel++; 2 -> incomeLevel++; 3 -> { heroVitalityLevel++; heroHp += 25 }; else -> heroPowerLevel++ }
        refreshUi()
        saveGame()
        return true
    }


    private fun reincarnationReward(): Int =
        (bossWins * 2 + (highestLevel() - 5).coerceAtLeast(0)).coerceAtLeast(0)

    private fun performReincarnation() {
        val earned = reincarnationReward()
        if (earned <= 0) {
            Unit
            return
        }
        reincarnationPoints = (reincarnationPoints.toLong() + earned).coerceAtMost(1_000_000_000L).toInt()
        reincarnationMultiplier = (reincarnationMultiplier + earned * 0.05).coerceAtMost(1_000_000_000.0)
        maxSwordTier = (maxSwordTier + 1).coerceAtMost(1000)
        board.fill(0)
        shopPurchaseCounts.fill(0)
        board[12] = 1
        board[13] = 1
        coins = 40.0
        incomeLevel = 0
        damageLevel = 0
        speedLevel = 0
        bossWins = 0
        bossHpLeft = -1.0
        bossHpMax = -1.0
        bossHpStage = -1
        bossHpLegacyFraction = -1.0
        manaCapacityLevel = 0
        manaRegenLevel = 0
        mana = 100.0
        lastManaTimestamp = System.currentTimeMillis()
        heroLevel = heroLevel.coerceAtLeast(1)
        heroVitalityLevel = 0
        heroPowerLevel = 0
        heroArmorLevel = 0
        heroVampirismLevel = 0
        heroCritDamageLevel = 0
        heroCritChanceLevel = 0
        heroHp = heroMaxHp()
        strikeCooldown = 0
        shieldCooldown = 0
        healCooldown = 0
        shieldCharges = 0
        bossAnimHitNext = false
        bossAnimCriticalNext = false
        bossAnimAbilityNext = null
        bossAnimAttackNext = false
        spawnElapsed = 0L
        selected = -1
        selectedSwordTier = 1
        saveGame()
        refreshUi()
        Unit
        showForgeScreen()
    }

    private fun showReincarnationConfirm() {
        clearPageViewReferences()
        val earned = reincarnationReward()
        val body = page("РЕИНКАРНАЦИЯ", "Начни новый цикл и получи постоянное усиление.")
        val confirmationText = if (isEnglish) {
            "YOU WILL RECEIVE  +" + earned + " REBIRTH POINTS\nTOTAL BONUS  ×" +
                "%.2f".format(reincarnationMultiplier) + " → ×" +
                "%.2f".format(reincarnationMultiplier + earned * 0.05) +
                "\n\nRESET: BOARD, GOLD, BOSS PROGRESS, STANDARD UPGRADES, MANA UPGRADES AND HERO ATTRIBUTE UPGRADES. MANA RETURNS TO 100." +
                "\n\nKEPT: HERO LEVEL AND XP, ARTIFACTS AND EQUIPMENT, HERO SKILLS, REBIRTH POINTS, GLOBAL MULTIPLIER AND SWORD MASTERY."
        } else {
            "ТЫ ПОЛУЧИШЬ  +" + earned + " ОЧКОВ РЕИНКАРНАЦИИ\nОБЩИЙ БОНУС  ×" +
                "%.2f".format(reincarnationMultiplier) + " → ×" +
                "%.2f".format(reincarnationMultiplier + earned * 0.05) +
                "\n\nСБРОСЯТСЯ: ПОЛЕ, ЗОЛОТО, ПРОГРЕСС БОССОВ, ОБЫЧНЫЕ УЛУЧШЕНИЯ, УЛУЧШЕНИЯ МАНЫ И УРОВНИ УЛУЧШЕНИЙ ГЕРОЯ. МАНА ВЕРНЁТСЯ К 100." +
                "\n\nСОХРАНЯТСЯ: УРОВЕНЬ И ОПЫТ ГЕРОЯ, АРТЕФАКТЫ И СНАРЯЖЕНИЕ, НАВЫКИ ГЕРОЯ, ОЧКИ РЕИНКАРНАЦИИ, ОБЩИЙ МНОЖИТЕЛЬ И МАСТЕРСТВО МЕЧЕЙ."
        }
        body.addView(TextView(this).apply {
            text = confirmationText
            textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(dp(8), dp(18), dp(8), dp(22))
        })
        body.addView(makeButton("ПОДТВЕРДИТЬ РЕИНКАРНАЦИЮ", true).apply {
            isEnabled = earned > 0
            alpha = if (earned > 0) 1f else .45f
            setOnClickListener { performReincarnation() }
        }, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(8) })
        body.addView(makeButton("ОТМЕНА · ПРОДОЛЖИТЬ ИГРУ", false).apply {
            setOnClickListener { showHero() }
        }, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8) })
        showPage(body, 3)
    }

    private fun artifactBonus(kind: String): Double =
        artifactInventory.filter { it.id in equippedArtifactIds && it.kind == kind && kind != "VAMPIRISM" }.sumOf { it.value.toDouble() }

    private fun rollArtifactDrop() {
        // Relics have a 50% chance to drop after a boss victory.
        if (Random.nextInt(100) >= 50) return
        val rarityRoll = Random.nextInt(53)
        val rarity = when { rarityRoll < 30 -> "COMMON"; rarityRoll < 45 -> "RARE"; rarityRoll < 50 -> "EPIC"; rarityRoll < 52 -> "LEGENDARY"; else -> "MYTHIC" }
        val grade = when (rarity) { "MYTHIC" -> 5; "LEGENDARY" -> 4; "EPIC" -> 3; "RARE" -> 2; else -> 1 }
        val kind = listOf("ARMOR", "CRIT_DAMAGE", "CRIT_CHANCE").random()
        val type = listOf("RING","SHIELD","AMULET","HAT","HELMET","ARMOR","BOOTS").random()
        val id = System.currentTimeMillis() + Random.nextLong(1L, 100000L)
        artifactInventory.add(Artifact(id, rarity, kind, grade, type))
        saveGame()
    }

    private fun rarityColor(rarity: String): Int = when(rarity) { "MYTHIC" -> 0xFFFF65E8.toInt(); "LEGENDARY" -> 0xFFFFD166.toInt(); "EPIC" -> 0xFFB18CFF.toInt(); "RARE" -> 0xFF65D9FF.toInt(); else -> 0xFF9BA8BC.toInt() }
    private fun rarityName(rarity: String): String = if (isEnglish) rarity else when(rarity) { "COMMON" -> "ОБЫЧНЫЙ"; "RARE" -> "РЕДКИЙ"; "EPIC" -> "ЭПИЧЕСКИЙ"; "LEGENDARY" -> "ЛЕГЕНДАРНЫЙ"; else -> "МИФИЧЕСКИЙ" }
    private fun artifactName(item: Artifact): String {
        val type = if (isEnglish) when(item.type) { "RING" -> "Ring"; "SHIELD" -> "Shield"; "AMULET" -> "Amulet"; "HAT" -> "Hat"; "HELMET" -> "Helmet"; "ARMOR" -> "Armor"; else -> "Boots" } else when(item.type) { "RING" -> "Кольцо"; "SHIELD" -> "Щит"; "AMULET" -> "Амулет"; "HAT" -> "Шляпа"; "HELMET" -> "Шлем"; "ARMOR" -> "Доспех"; else -> "Сапоги" }
        return rarityName(item.rarity) + " " + type
    }
    private fun salvageReward(item: Artifact): Int = when(item.rarity) { "COMMON" -> 1; "RARE" -> 2; "EPIC" -> 5; "LEGENDARY" -> 12; else -> 25 }

    private fun artifactBonusDisplay(item: Artifact): String {
        val rarity = if (isEnglish) item.rarity else when (item.rarity) { "COMMON" -> "ОБЫЧНЫЙ"; "RARE" -> "РЕДКИЙ"; "EPIC" -> "ЭПИЧЕСКИЙ"; "LEGENDARY" -> "ЛЕГЕНДАРНЫЙ"; else -> "МИФИЧЕСКИЙ" }
        val effectiveKind = if (item.kind == "VAMPIRISM") "ARMOR" else item.kind
        val kind = if (isEnglish) effectiveKind.replace("_", " ") else when (effectiveKind) { "ARMOR" -> "БРОНЯ"; "CRIT_DAMAGE" -> "КРИТ. УРОН"; else -> "ШАНС КРИТА" }
        val value = when (effectiveKind) { "ARMOR" -> "+" + item.value * 3 + "%"; "CRIT_DAMAGE" -> "+" + item.value * 15 + "%"; else -> "+" + item.value + "%" }
        return rarity + " · " + kind + " · " + value
    }

    private fun showEquipment() {
        clearPageViewReferences()
        val body = page(if (isEnglish) "EQUIPMENT" else "СНАРЯЖЕНИЕ", "")
        val equippedHeader = TextView(this).apply {
            text = (if (isEnglish) "EQUIPPED " else "НАДЕТО ") + equippedArtifactIds.size + "/" + artifactSlotCount
            textSize = 12f; setTextColor(Color.rgb(118,207,255)); gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(5))
        }
        body.addView(equippedHeader)
        val chancePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8),dp(7),dp(8),dp(7))
            background = GradientDrawable().apply { setColor(Color.rgb(17,27,54)); cornerRadius = dp(11).toFloat() }
        }
        chancePanel.addView(TextView(this).apply {
            text = if (isEnglish) "BOSS DROP CHANCE" else "ШАНС ВЫПАДЕНИЯ С БОССА"
            textSize = 10f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        chancePanel.addView(TextView(this).apply {
            text = if (isEnglish)
                "TOTAL DROP 50% · RARITY WEIGHTS: COMMON 30 · RARE 15 · EPIC 5 · LEGENDARY 2 · MYTHIC 1"
            else "ОБЩИЙ ШАНС 50% · ВЕС РЕДКОСТИ: ОБЫЧНЫЙ 30 · РЕДКИЙ 15 · ЭПИЧЕСКИЙ 5 · ЛЕГЕНДАРНЫЙ 2 · МИФИЧЕСКИЙ 1"
            textSize = 9f; setTextColor(Color.rgb(174,193,229)); maxLines = 3
        })
        body.addView(chancePanel,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(7) })

        val slotButtons = linkedMapOf<Int, Button>()
        fun updateSlotButtons() {
            slotButtons.forEach { (slot, button) ->
                val cost = if (slot == 4) 50 else 100
                val unlocked = slot <= artifactSlotCount
                button.text = when {
                    unlocked -> (if (isEnglish) "SLOT " else "СЛОТ ") + slot + (if (isEnglish) " UNLOCKED" else " ОТКРЫТ")
                    else -> (if (isEnglish) "UNLOCK RELIC SLOT " else "ОТКРЫТЬ СЛОТ РЕЛИКВИИ ") +
                        slot + " · " + cost + (if (isEnglish) " RP" else " ОР")
                }
                button.isEnabled = !unlocked && slot == artifactSlotCount + 1 && reincarnationPoints >= cost
                button.alpha = if (unlocked) .45f else if (button.isEnabled) 1f else .45f
            }
        }
        if (artifactSlotCount < 5) {
            for (slot in (artifactSlotCount + 1)..5) {
                val slotButton = makeButton("", false)
                slotButton.setOnClickListener {
                    val cost = if (slot == 4) 50 else 100
                    if (slot == artifactSlotCount + 1 && reincarnationPoints >= cost) {
                        reincarnationPoints -= cost
                        artifactSlotCount = slot
                        saveGame()
                        refreshUi()
                        equippedHeader.text = (if (isEnglish) "EQUIPPED " else "НАДЕТО ") +
                            equippedArtifactIds.size + "/" + artifactSlotCount
                        updateSlotButtons()
                        slotButton.animate().alpha(.75f).setDuration(80).withEndAction {
                            slotButton.animate().alpha(.45f).setDuration(120).start()
                        }.start()
                    }
                }
                slotButtons[slot] = slotButton
                body.addView(slotButton,LinearLayout.LayoutParams(-1, dp(40)).apply { bottomMargin = dp(4) })
            }
            updateSlotButtons()
        }

        val emptyView = TextView(this).apply {
            text = if (isEnglish) "No artifacts yet" else "Артефактов пока нет"
            textSize = 12f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(dp(8),dp(15),dp(8),dp(15))
            visibility = if (artifactInventory.isEmpty()) View.VISIBLE else View.GONE
        }
        body.addView(emptyView)

        artifactInventory.sortedByDescending { it.id }.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6),dp(5),dp(6),dp(5))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(17,27,54)); cornerRadius = dp(11).toFloat()
                    setStroke(dp(1), rarityColor(item.rarity))
                }
            }
            row.addView(ArtifactView(this,item.type,item.rarity),LinearLayout.LayoutParams(dp(58),dp(58)))
            val details = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(6),0,dp(3),0)
            }
            details.addView(TextView(this).apply {
                text = translateText(artifactName(item)); textSize = 10f
                setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; maxLines = 1
            })
            details.addView(TextView(this).apply {
                text = translateText(artifactBonusDisplay(item)); textSize = 9f
                setTextColor(Color.rgb(174,193,229)); maxLines = 2
            })
            var isEquipped = item.id in equippedArtifactIds
            val equipButton = makeButton("", isEquipped).apply {
                textSize = 8f
                setOnClickListener {
                    if (isEquipped) {
                        equippedArtifactIds.remove(item.id)
                        isEquipped = false
                    } else if (equippedArtifactIds.size < artifactSlotCount) {
                        equippedArtifactIds.add(item.id)
                        isEquipped = true
                    } else {
                        Toast.makeText(this@MainActivity,
                            if (isEnglish) "All relic slots are full." else "Все слоты реликвий заняты.",
                            Toast.LENGTH_SHORT).show()
                    }
                    text = if (isEquipped) (if (isEnglish) "UNEQUIP" else "СНЯТЬ")
                        else (if (isEnglish) "EQUIP" else "НАДЕТЬ")
                    saveGame()
                    refreshUi()
                    equippedHeader.text = (if (isEnglish) "EQUIPPED " else "НАДЕТО ") +
                        equippedArtifactIds.size + "/" + artifactSlotCount
                }
            }
            equipButton.text = if (isEquipped) (if (isEnglish) "UNEQUIP" else "СНЯТЬ")
                else (if (isEnglish) "EQUIP" else "НАДЕТЬ")
            details.addView(equipButton,LinearLayout.LayoutParams(dp(90),dp(30)).apply { topMargin = dp(3) })
            row.addView(details,LinearLayout.LayoutParams(0,-2,1f))
            val breakButton = makeButton(
                (if (isEnglish) "BREAK\\n+" else "РАЗБИТЬ\\n+") + salvageReward(item) +
                    (if (isEnglish) " RP" else " ОР"), false
            ).apply {
                textSize = 8f
                setOnClickListener {
                    val reward = salvageReward(item)
                    reincarnationPoints = (reincarnationPoints.toLong() + reward)
                        .coerceAtMost(1_000_000_000L).toInt()
                    artifactInventory.removeAll { it.id == item.id }
                    equippedArtifactIds.remove(item.id)
                    saveGame()
                    refreshUi()
                    equippedHeader.text = (if (isEnglish) "EQUIPPED " else "НАДЕТО ") +
                        equippedArtifactIds.size + "/" + artifactSlotCount
                    emptyView.visibility = if (artifactInventory.isEmpty()) View.VISIBLE else View.GONE
                    row.animate().alpha(0f).setDuration(150).withEndAction { body.removeView(row) }.start()
                    updateSlotButtons()
                }
            }
            row.addView(breakButton,LinearLayout.LayoutParams(dp(76),dp(52)))
            body.addView(row,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(4) })
        }
        showPage(body,3)
    }


    private fun heroUpgradeCost(level: Int, kind: Int): Long {
        val base = intArrayOf(150,175,190,190,165,195)[kind]
        return (base * (level + 1.0).pow(2.0) * 1.12.pow(level.toDouble())).coerceAtMost(9_000_000_000_000_000.0).roundToLong()
    }

    private fun buyHeroUpgrade(kind: Int): Boolean {
        val level = when(kind) { 0 -> heroArmorLevel; 1 -> heroVampirismLevel; 2 -> heroCritDamageLevel; 3 -> heroCritChanceLevel; 4 -> heroVitalityLevel; else -> heroPowerLevel }
        if (kind == 1 && level >= 50) return false
        val cost = heroUpgradeCost(level,kind)
        if (coins < cost.toDouble()) return false
        coins -= cost.toDouble()
        when(kind) { 0 -> heroArmorLevel++; 1 -> heroVampirismLevel = (heroVampirismLevel + 1).coerceAtMost(50); 2 -> heroCritDamageLevel++; 3 -> heroCritChanceLevel++; 4 -> { heroVitalityLevel++; heroHp = (heroHp + 25).coerceAtMost(heroMaxHp()) }; else -> heroPowerLevel++ }
        saveGame()
        refreshUi()
        return true
    }

    private fun addHeroUpgradeCard(body: LinearLayout, kind: Int, title: String, description: String) {
        val level = when(kind) { 0 -> heroArmorLevel; 1 -> heroVampirismLevel; 2 -> heroCritDamageLevel; 3 -> heroCritChanceLevel; 4 -> heroVitalityLevel; else -> heroPowerLevel }
        val cost = heroUpgradeCost(level,kind)
        val capped = kind == 1 && level >= 50
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8),dp(5),dp(6),dp(5)); background = GradientDrawable().apply { setColor(Color.rgb(17,27,54)); cornerRadius = dp(10).toFloat(); setStroke(dp(1),Color.rgb(38,58,91)) } }
        fun descriptionFor(currentLevel: Int): String =
            if (kind == 1) (if (isEnglish) "+0.0025% · " else "+0,0025% · ") + "%.4f".format(currentLevel.coerceAtMost(50) * .0025) + (if (isEnglish) "/0.125% max · 0.5% HP heal cap/hit" else "/0,125% максимум · лимит лечения 0,5% ОЗ/удар")
            else if (kind == 4) (if (isEnglish) "+25 max HP · +3 HP/sec" else "+25 к макс. ОЗ · +3 ОЗ/с") else description
        val details = TextView(this).apply { text = title + " · " + level + "\n" + descriptionFor(level); textSize = 10f; setTextColor(Color.rgb(210,220,239)); maxLines = 2 }
        row.addView(details, LinearLayout.LayoutParams(0,-2,1f))
        val upgradeButton = makeButton(if(capped) "MAX" else compactNumber(cost.toDouble()) + " зол.",false)
        upgradeButton.textSize = 9f
        upgradeButton.isEnabled = !capped
        upgradeButton.alpha = if(capped) .4f else 1f
        upgradeButton.setOnClickListener {
            if (buyHeroUpgrade(kind)) {
                val newLevel = when(kind) { 0 -> heroArmorLevel; 1 -> heroVampirismLevel; 2 -> heroCritDamageLevel; 3 -> heroCritChanceLevel; 4 -> heroVitalityLevel; else -> heroPowerLevel }
                val newCost = heroUpgradeCost(newLevel,kind)
                val newCapped = kind == 1 && newLevel >= 50
                details.text = title + " · " + newLevel + "\n" + descriptionFor(newLevel)
                upgradeButton.text = if(newCapped) "MAX" else compactNumber(newCost.toDouble()) + (if (isEnglish) " GOLD" else " зол.")
                upgradeButton.isEnabled = !newCapped
                upgradeButton.alpha = if(newCapped) .4f else 1f
                heroPageStatsView?.text = (if (isEnglish) "LEVEL " else "УРОВЕНЬ ") + heroLevel + " · " + heroHp + "/" + heroMaxHp() + (if (isEnglish) " HP" else " ОЗ")
                heroPagePortrait?.setHealth(heroHp.toFloat() / heroMaxHp())
            }
        }
        row.addView(upgradeButton, LinearLayout.LayoutParams(dp(84),dp(36)))
        body.addView(row,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(4) })
    }

    private fun showHero(restoreScrollY: Int = 0) {
        clearPageViewReferences()
        val body = page(if (isEnglish) "HERO" else "ГЕРОЙ", "")
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8),dp(7),dp(8),dp(7)); background = GradientDrawable().apply { setColor(Color.rgb(17,27,54)); cornerRadius = dp(14).toFloat() } }
        val portrait = HeroView(this)
        heroPagePortrait = portrait
        portrait.setHealth(heroHp.toFloat() / heroMaxHp())
        top.addView(portrait,LinearLayout.LayoutParams(dp(92),dp(106)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(9),0,0,0) }
        val stats = TextView(this).apply { text = (if (isEnglish) "LEVEL " else "УРОВЕНЬ ") + heroLevel + " · " + heroHp + "/" + heroMaxHp() + (if (isEnglish) " HP" else " ОЗ"); textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD }
        heroPageStatsView = stats
        info.addView(stats)
        val xpText = TextView(this).apply { text = (if (isEnglish) "HERO XP " else "ОПЫТ ГЕРОЯ ") + heroXp + "/" + xpForNextLevel(); textSize = 10f; setTextColor(Color.rgb(165,184,224)) }
        heroPageXpTextView = xpText
        info.addView(xpText)
        val xpBar = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max = 1000; progress = xpProgress(); progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(91,174,255)) }
        heroPageXpBar = xpBar
        info.addView(xpBar,LinearLayout.LayoutParams(-1,dp(8)).apply { topMargin = dp(4) })
        info.addView(TextView(this).apply { text = "×" + "%.2f".format(reincarnationMultiplier) + "  ·  " + (if (isEnglish) "RP " else "ОР ") + reincarnationPoints + "  ·  +" + reincarnationReward(); textSize = 10f; setTextColor(Color.rgb(118,207,255)); setPadding(0,dp(6),0,0) })
        top.addView(info,LinearLayout.LayoutParams(0,-2,1f))
        body.addView(top,LinearLayout.LayoutParams(-1,-2))
        body.addView(makeButton(if (isEnglish) "EQUIPMENT · " + equippedArtifactIds.size + "/" + artifactSlotCount else "СНАРЯЖЕНИЕ · " + equippedArtifactIds.size + "/" + artifactSlotCount,false).apply { setOnClickListener { showEquipment() } },LinearLayout.LayoutParams(-1,dp(39)).apply { topMargin = dp(5) })
        body.addView(makeButton(if (isEnglish) "REBIRTH · +" + reincarnationReward() + " RP" else "РЕИНКАРНАЦИЯ · +" + reincarnationReward() + " ОР",true).apply { setOnClickListener { showReincarnationConfirm() } },LinearLayout.LayoutParams(-1,dp(40)).apply { topMargin = dp(4) })
        val manaCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(9),dp(6),dp(9),dp(6)); background = GradientDrawable().apply { setColor(Color.rgb(15,35,59)); cornerRadius = dp(11).toFloat() } }
        val manaText = TextView(this).apply { text = (if (isEnglish) "MANA " else "МАНА ") + mana.toInt() + "/" + maxMana().toInt(); textSize = 12f; setTextColor(Color.rgb(118,207,255)); typeface = Typeface.DEFAULT_BOLD }
        heroPageManaTextView = manaText
        manaCard.addView(manaText)
        val manaBar = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max = maxMana().toInt().coerceAtLeast(1); progress = mana.toInt(); progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(78,180,255)) }
        heroPageManaBar = manaBar
        manaCard.addView(manaBar,LinearLayout.LayoutParams(-1,dp(7)).apply { topMargin = dp(3) })
        manaCard.addView(TextView(this).apply { text = (if (isEnglish) "REGEN " else "РЕГЕНЕРАЦИЯ ") + "%.2f".format(manaRegenPerSecond()) + (if (isEnglish) "/SEC" else "/С"); textSize = 9f; setTextColor(Color.rgb(174,193,229)) })
        body.addView(manaCard,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(6) })
        addManaUpgrade(body,true)
        addManaUpgrade(body,false)
        body.addView(TextView(this).apply { text = if (isEnglish) "COMBAT SKILLS · REBIRTH POINTS" else "БОЕВЫЕ НАВЫКИ · ОЧКИ РЕИНКАРНАЦИИ"; textSize = 11f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; setPadding(0,dp(9),0,dp(3)) })
        val ranks = intArrayOf(heroSkillStrike,heroSkillShield,heroSkillHeal)
        val titles = if (isEnglish) arrayOf("ARCANE STRIKE","GUARDIAN AEGIS","VITAL SURGE") else arrayOf("ТАЙНЫЙ УДАР","ЭГИДА ХРАНИТЕЛЯ","ВСПЛЕСК ЖИЗНИ")
        for (i in 0..2) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val rankText = TextView(this).apply { text = titles[i] + " · " + ranks[i]; textSize = 10f; setTextColor(Color.rgb(210,220,239)) }
            row.addView(rankText,LinearLayout.LayoutParams(0,dp(34),1f))
            val skillButton = makeButton((3 + ranks[i] * 3).toString() + " RP",false).apply {
                textSize = 9f; isEnabled = reincarnationPoints >= 3 + ranks[i] * 3; alpha = if (isEnabled) 1f else .45f
                setOnClickListener {
                    val currentRank = when(i) { 0 -> heroSkillStrike; 1 -> heroSkillShield; else -> heroSkillHeal }
                    val currentCost = 3 + currentRank * 3
                    if (reincarnationPoints >= currentCost) {
                        reincarnationPoints -= currentCost
                        when(i) { 0 -> heroSkillStrike++; 1 -> heroSkillShield++; else -> heroSkillHeal++ }
                        val updatedRank = currentRank + 1
                        val updatedCost = 3 + updatedRank * 3
                        rankText.text = titles[i] + " · " + updatedRank
                        text = "$updatedCost RP"
                        saveGame(); refreshUi()
                        isEnabled = reincarnationPoints >= updatedCost
                        alpha = if (isEnabled) 1f else .45f
                    }
                }
            }
            row.addView(skillButton,LinearLayout.LayoutParams(dp(72),dp(32)))
            body.addView(row)
        }
        body.addView(TextView(this).apply { text = if (isEnglish) "HERO ATTRIBUTES · GOLD" else "ХАРАКТЕРИСТИКИ ГЕРОЯ · ЗОЛОТО"; textSize = 11f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; setPadding(0,dp(9),0,dp(3)) })
        addHeroUpgradeCard(body,0,if(isEnglish) "ARMOR" else "БРОНЯ",if(isEnglish) "−4% incoming damage" else "−4% входящего урона")
        addHeroUpgradeCard(body,1,if(isEnglish) "VAMPIRISM" else "ВАМПИРИЗМ",if(isEnglish) "0.0025% per level · max 0.125% · healing capped per hit" else "0,0025% за уровень · максимум 0,125% · лечение ограничено за удар")
        addHeroUpgradeCard(body,2,if(isEnglish) "CRIT DAMAGE" else "КРИТ. УРОН",if(isEnglish) "+25% crit multiplier" else "+25% множителя крита")
        addHeroUpgradeCard(body,3,if(isEnglish) "CRIT CHANCE" else "ШАНС КРИТА",if(isEnglish) "+2% critical chance" else "+2% шанса крита")
        addHeroUpgradeCard(body,4,if(isEnglish) "VITALITY" else "ЖИВУЧЕСТЬ",if(isEnglish) "+25 max HP · +3 HP/sec" else "+25 к максимальному ОЗ · +3 ОЗ/с")
        addHeroUpgradeCard(body,5,if(isEnglish) "POWER" else "СИЛА",if(isEnglish) "+1% sword damage" else "+1% к урону мечей")
        showPage(body,3)
        if (restoreScrollY > 0) pageScrollView?.post { pageScrollView?.scrollTo(0, restoreScrollY) }
    }

    private fun showBoss() {
        clearPageViewReferences()
        val boss = currentBoss()
        val body = page("АРЕНА БОССОВ", "")
        val bossArt = BossView(this).apply {
            setBoss(boss.design.seed, boss.design.archetype, boss.design.biome)
        }
        bossView = bossArt
        bossVisualEncounter = bossWins
        body.addView(bossArt, LinearLayout.LayoutParams(
            -1, dp((resources.configuration.screenHeightDp * 0.34f).toInt().coerceIn(190, 280))
        ))

        val bossName = TextView(this).apply {
            text = (if (isEnglish) "ENCOUNTER " else "БОЙ ") + (bossWins + 1) + " · " +
                (if (isEnglish) boss.design.nameEn else boss.design.nameRu)
            textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(7), 0, dp(4))
        }
        bossPageNameView = bossName
        body.addView(bossName)

        val dungeonName = if (isEnglish) boss.design.dungeonEn else boss.design.dungeonRu
        val eventName = if (isEnglish) boss.design.eventEn else boss.design.eventRu
        val eventDescription = if (isEnglish) boss.design.eventDescriptionEn else boss.design.eventDescriptionRu
        val eventView = TextView(this).apply {
            text = dungeonName + "  ·  " + eventName + "\n" + eventDescription
            textSize = 10f; setTextColor(Color.rgb(160, 190, 232)); gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f); setPadding(dp(6), dp(3), dp(6), dp(7))
        }
        bossPageEventView = eventView
        body.addView(eventView)

        val hpBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; progress = bossHealthProgress(bossHpLeft, boss.hp)
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(255, 91, 112))
        }
        bossPageHpBar = hpBar
        val hpText = TextView(this).apply {
            textSize = 11f; setTextColor(Color.rgb(220,225,242)); gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(6))
        }
        bossPageHpTextView = hpText
        body.addView(hpText)
        body.addView(hpBar, LinearLayout.LayoutParams(-1, dp(12)))

        val feedback = TextView(this).apply {
            text = ""; textSize = 12f; setTextColor(Color.rgb(255, 207, 117))
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(2))
        }
        bossPageCombatFeedbackView = feedback
        body.addView(feedback)

        val status = TextView(this).apply {
            textSize = 12f; setTextColor(Color.rgb(173,194,232)); gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(6))
        }
        bossPageStatusView = status
        body.addView(status)

        val quickButton = makeButton(if (isEnglish) "⚔ QUICK STRIKE" else "⚔ БЫСТРЫЙ УДАР", true).apply {
            setOnClickListener {
                resolveHeroAction(currentBoss(), 1.0, effect = "QUICK", actionKind = "QUICK")
            }
        }
        bossPageQuickButton = quickButton
        body.addView(quickButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(6) })

        val strikeButton = makeButton(
            if (isEnglish) "✦ ARCANE STRIKE · 25 MANA" else "✦ ТАЙНЫЙ УДАР · 25 МАНЫ", false
        ).apply {
            setOnClickListener {
                if (spendMana(strikeManaCost())) {
                    resolveHeroAction(currentBoss(), 3.0 + heroSkillStrike * .75, 2, "ARCANE", "ARCANE")
                }
            }
        }
        bossPageStrikeButton = strikeButton
        body.addView(strikeButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(5) })

        val shieldButton = makeButton(
            if (isEnglish) "◈ GUARDIAN AEGIS · 20 MANA" else "◈ ЭГИДА ХРАНИТЕЛЯ · 20 МАНЫ", false
        ).apply {
            setOnClickListener {
                if (!spendMana(shieldManaCost())) return@setOnClickListener
                shieldCharges = 1
                shieldCooldown = 4
                resolveHeroAction(currentBoss(), 0.0, effect = "SHIELD", actionKind = "SHIELD")
            }
        }
        bossPageShieldButton = shieldButton
        body.addView(shieldButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(5) })

        val healButton = makeButton(
            if (isEnglish) "♥ VITAL SURGE · 30 MANA" else "♥ ВСПЛЕСК ЖИЗНИ · 30 МАНЫ", false
        ).apply {
            setOnClickListener {
                if (!spendMana(healManaCost())) return@setOnClickListener
                val healing = (heroMaxHp() * (.25 + heroSkillHeal * .05)).roundToInt()
                heroHp = (heroHp + healing).coerceAtMost(heroMaxHp())
                healCooldown = 4
                resolveHeroAction(currentBoss(), 0.0, effect = "HEAL", actionKind = "HEAL")
            }
        }
        bossPageHealButton = healButton
        body.addView(healButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(5) })

        body.addView(TextView(this).apply {
            text = if (isEnglish)
                "Bosses grow stronger with every victory. Each encounter has a new form, dungeon and random event."
            else "Каждая победа усиливает следующих боссов. У каждого боя новая форма, подземелье и случайное событие."
            textSize = 10f; setTextColor(Color.rgb(145,164,203)); gravity = Gravity.CENTER
            setPadding(dp(6), dp(9), dp(6), dp(6))
        })
        showPage(body, 4)
        refreshBossPageUi()
    }

    private fun resolveHeroAction(
        boss: Boss,
        multiplier: Double,
        cooldown: Int = 0,
        effect: String? = null,
        actionKind: String = "QUICK"
    ) {
        if (activeTab != 4 || bossHpLeft <= 0.0) return
        var actualDamage = 0.0
        var critical = false

        bossAnimHitNext = multiplier > 0.0
        bossAnimCriticalNext = false
        bossAnimAbilityNext = effect
        bossAnimAttackNext = false

        if (multiplier > 0.0) {
            val rawDamage = totalDamageValue() * multiplier
            actualDamage = (rawDamage - boss.armor).coerceAtLeast(1.0).coerceAtMost(1.0e280)
            val critChance = (0.05 + heroCritChanceLevel * 0.02 + artifactBonus("CRIT_CHANCE") * 0.01).coerceAtMost(0.75)
            critical = Random.nextDouble() < critChance
            if (critical) {
                val critMultiplier = 1.5 + heroCritDamageLevel * 0.25 + artifactBonus("CRIT_DAMAGE") * 0.15
                actualDamage = (actualDamage * critMultiplier).coerceAtMost(1.0e280)
            }
            bossHpLeft = (bossHpLeft - actualDamage).coerceAtLeast(0.0)
            bossView?.playPlayerAttack(actionKind, critical)
            playSound(if (critical) "critical" else "hit")

            // Healing from vampirism can never exceed 0.5% of max HP per hit.
            // Boss counterattacks scale with hero HP, so large damage values cannot create immortality.
            val vampirism = (heroVampirismLevel.coerceAtMost(50) * 0.000025).coerceAtMost(0.00125)
            if (vampirism > 0.0) {
                val rawHeal = (actualDamage * vampirism).coerceAtLeast(0.0)
                val healCap = (heroMaxHp() * 0.005).roundToInt().coerceAtLeast(1)
                val actualHeal = min(rawHeal, healCap.toDouble()).roundToInt()
                heroHp = (heroHp + actualHeal).coerceAtMost(heroMaxHp())
            }
            bossPageCombatFeedbackView?.text = when {
                critical -> (if (isEnglish) "CRITICAL HIT!  " else "КРИТИЧЕСКИЙ УДАР!  ") + compactNumber(actualDamage)
                actionKind == "ARCANE" -> (if (isEnglish) "ARCANE STRIKE  " else "ТАЙНЫЙ УДАР  ") + compactNumber(actualDamage)
                else -> (if (isEnglish) "HIT  " else "УДАР  ") + compactNumber(actualDamage)
            }
        } else {
            bossView?.playPlayerAttack(effect ?: actionKind, false)
            bossPageCombatFeedbackView?.text = when (effect) {
                "SHIELD" -> if (isEnglish) "GUARDIAN AEGIS ACTIVATED" else "ЭГИДА ХРАНИТЕЛЯ АКТИВИРОВАНА"
                "HEAL" -> if (isEnglish) "VITAL SURGE ACTIVATED" else "ВСПЛЕСК ЖИЗНИ АКТИВИРОВАН"
                else -> ""
            }
        }

        if (bossHpLeft > 0.0) {
            bossAnimAttackNext = true
            bossView?.playBossAttack(boss.design.attackStyle)
            val attackRatio = boss.design.attackMultiplier.coerceIn(.08, .68)
            var incoming = (heroMaxHp() * attackRatio * (.92 + Random.nextDouble() * .16))
                .roundToInt().coerceAtLeast(1)
            val armorReduction = (heroArmorLevel * 0.04 + artifactBonus("ARMOR") * 0.03).coerceAtMost(0.80)
            incoming = (incoming * (1.0 - armorReduction)).roundToInt().coerceAtLeast(1)
            if (shieldCharges > 0) {
                val reduction = (.45 + heroSkillShield * .10).coerceAtMost(.9)
                incoming = (incoming * (1.0 - reduction)).roundToInt().coerceAtLeast(1)
                shieldCharges--
            }
            heroHp = (heroHp - incoming).coerceAtLeast(0)
            if (heroHp == 0) {
                heroHp = (heroMaxHp() * .4).roundToInt().coerceAtLeast(1)
                if (!Random.nextBoolean()) {
                    // In half of defeats, the boss recovers its health; otherwise damage is preserved.
                    bossHpLeft = boss.hp
                }
                bossPageCombatFeedbackView?.text = if (isEnglish)
                    "THE HERO RETREATS · BOSS DAMAGE " + (if (bossHpLeft == boss.hp) "RESET" else "PRESERVED")
                else "ГЕРОЙ ОТСТУПИЛ · УРОН БОССУ " + (if (bossHpLeft == boss.hp) "СБРОШЕН" else "СОХРАНЁН")
            }
            if (strikeCooldown > 0) strikeCooldown--
            if (shieldCooldown > 0) shieldCooldown--
            if (healCooldown > 0) healCooldown--
            if (cooldown > 0) strikeCooldown = cooldown
        }

        if (bossHpLeft <= 0.0) {
            bossHpLeft = 0.0
            playSound("victory")
            val adMultiplier = if (adBossRewardBoostPending) 1.5 else 1.0
            val bossGoldReward = (boss.reward * boss.design.rewardMultiplier *
                reincarnationMultiplier * adMultiplier).coerceAtMost(1.0e280)
            coins = (coins + bossGoldReward).coerceAtMost(1.0e280)
            if (adMultiplier > 1.0) {
                Toast.makeText(this, (if (isEnglish) "Boss ad bonus applied: +" else "Бонус рекламы босса применён: +") +
                    compactNumber(bossGoldReward), Toast.LENGTH_LONG).show()
            }
            adBossRewardBoostPending = false
            awardBossExperience(bossWins)
            rollArtifactDrop()
            bossWins++
            bossHpLeft = -1.0
            bossHpMax = -1.0
            bossHpStage = -1
            shieldCharges = 0
            bossPageCombatFeedbackView?.text = if (isEnglish) "VICTORY! NEXT BOSS IS STRONGER" else "ПОБЕДА! СЛЕДУЮЩИЙ БОСС СТАНЕТ СИЛЬНЕЕ"
        }

        refreshUi()
        saveGame()
        saveBossProgress()
    }

    private fun initializeRewardedAds() {
        rewardedAdLoader = RewardedAdLoader(this)
        loadRewardedAd()
    }

    private fun requestAdReward(rewardType: String) {
        if (isActivityDestroyed || isRewardedAdShowing) return
        pendingAdReward = rewardType
        val loadedAd = rewardedAd
        if (loadedAd != null) {
            pendingAdReward = null
            showRewardedAd(loadedAd, rewardType)
            return
        }
        Toast.makeText(this, if (isEnglish) "Loading a test ad…" else "Загружаю тестовую рекламу…", Toast.LENGTH_SHORT).show()
        loadRewardedAd()
    }

    private var isRewardedAdShowing = false

    private fun loadRewardedAd() {
        if (isActivityDestroyed || isRewardedAdLoading || rewardedAd != null) return
        val loader = rewardedAdLoader ?: RewardedAdLoader(this).also { rewardedAdLoader = it }
        isRewardedAdLoading = true
        val request = AdRequest.Builder(rewardedAdUnitId).build()
        loader.loadAd(request, object : RewardedAdLoadListener {
            override fun onAdLoaded(ad: RewardedAd) {
                isRewardedAdLoading = false
                if (isActivityDestroyed) {
                    ad.setAdEventListener(null)
                    return
                }
                rewardedAd = ad
                val requestedReward = pendingAdReward
                if (requestedReward != null) {
                    pendingAdReward = null
                    showRewardedAd(ad, requestedReward)
                }
            }

            override fun onAdFailedToLoad(error: AdRequestError) {
                isRewardedAdLoading = false
                pendingAdReward = null
                if (!isActivityDestroyed) {
                    Toast.makeText(this@MainActivity,
                        if (isEnglish) "Test ad is unavailable. Try again later." else "Тестовая реклама пока недоступна. Попробуй позже.",
                        Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    private fun showRewardedAd(ad: RewardedAd, rewardType: String) {
        if (isActivityDestroyed || isRewardedAdShowing) return
        activeAdReward = rewardType
        rewardGrantedForCurrentAd = false
        isRewardedAdShowing = true
        ad.setAdEventListener(object : RewardedAdEventListener {
            override fun onAdShown() = Unit

            override fun onAdFailedToShow(error: AdError) {
                finishRewardedAd(ad)
                if (!isActivityDestroyed) {
                    Toast.makeText(this@MainActivity,
                        if (isEnglish) "Ad could not be shown. No reward was used." else "Не удалось показать рекламу. Бонус не потрачен.",
                        Toast.LENGTH_LONG).show()
                }
                loadRewardedAd()
            }

            override fun onAdDismissed() {
                finishRewardedAd(ad)
                loadRewardedAd()
            }

            override fun onAdClicked() = Unit
            override fun onAdImpression(impressionData: ImpressionData?) = Unit

            override fun onRewarded(reward: Reward) {
                if (rewardGrantedForCurrentAd) return
                rewardGrantedForCurrentAd = true
                grantAdReward(rewardType)
            }
        })
        ad.show(this)
    }

    private fun finishRewardedAd(ad: RewardedAd) {
        ad.setAdEventListener(null)
        if (rewardedAd === ad) rewardedAd = null
        activeAdReward = null
        isRewardedAdShowing = false
    }

    private fun grantAdReward(rewardType: String) {
        when (rewardType) {
            "op" -> {
                reincarnationPoints = (reincarnationPoints.toLong() + 50L).coerceAtMost(1_000_000_000L).toInt()
                saveGame()
                refreshUi()
                Toast.makeText(this, if (isEnglish) "+50 reincarnation points received!" else "Получено +50 очков реинкарнации!", Toast.LENGTH_LONG).show()
            }
            "income" -> {
                val now = System.currentTimeMillis()
                adIncomeBoostUntil = maxOf(now, adIncomeBoostUntil) + 5L * 60L * 1000L
                Toast.makeText(this, if (isEnglish) "Income doubled for 5 minutes!" else "Доход удвоен на 5 минут!", Toast.LENGTH_LONG).show()
            }
            "boss" -> {
                adBossRewardBoostPending = true
                Toast.makeText(this, if (isEnglish) "Next boss victory reward +50%!" else "Награда за следующего босса увеличена на 50%!", Toast.LENGTH_LONG).show()
            }
        }
        saveGame()
        if (!isActivityDestroyed) {
            refreshUi()
            if (activeTab == 0) showSettings()
        }
    }

    private fun loadLocalAiModel() {
        val modelFile = File(filesDir, "sword_design_model_v1.json")
        if (modelFile.exists()) {
            try {
                val model = LocalSwordAI.fromJson(modelFile.readText())
                localSwordAi = model
                arsenalPreviewView?.setAiModel(model)
                aiStatus.text = if (isEnglish) "✦ LOCAL AI · OFFLINE" else "✦ ЛОКАЛЬНЫЙ ИИ · РАБОТАЕТ ОФЛАЙН"
                return
            } catch (_: Exception) { modelFile.delete() }
        }
        aiStatus.text = if (isEnglish) "LOCAL AI · DOWNLOADING MODEL" else "ЛОКАЛЬНЫЙ ИИ · ПЕРВАЯ ЗАГРУЗКА МОДЕЛИ"
        Thread({
            var connection: HttpURLConnection? = null
            try {
                connection = URL("https://raw.githubusercontent.com/Agreto325/-/main/InfiniteSwords/ai/sword_design_model.json")
                    .openConnection() as HttpURLConnection
                connection.connectTimeout = 12000
                connection.readTimeout = 12000
                connection.requestMethod = "GET"
                connection.connect()
                if (connection.responseCode !in 200..299) error("Model download failed: HTTP " + connection.responseCode)
                val modelText = connection.inputStream.bufferedReader().use { it.readText() }
                require(modelText.toByteArray(Charsets.UTF_8).size <= 1_048_576) { "Model file is too large" }
                val model = LocalSwordAI.fromJson(modelText)
                val tempFile = File(filesDir, "sword_design_model_v1.json.tmp")
                tempFile.writeText(modelText)
                if (!tempFile.renameTo(modelFile)) {
                    modelFile.writeText(modelText)
                    tempFile.delete()
                }
                runOnUiThread {
                    if (!isActivityDestroyed) {
                        localSwordAi = model
                        arsenalPreviewView?.setAiModel(model)
                        aiStatus.text = if (isEnglish) "✦ LOCAL AI · READY OFFLINE" else "✦ ЛОКАЛЬНЫЙ ИИ · СОХРАНЁН ДЛЯ РАБОТЫ ОФЛАЙН"
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (!isActivityDestroyed && ::aiStatus.isInitialized) {
                        aiStatus.text = if (isEnglish) "LOCAL AI · BUILT-IN GENERATOR" else "ЛОКАЛЬНЫЙ ИИ · ВСТРОЕННЫЙ ГЕНЕРАТОР"
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }, "sword-ai-model-download").start()
    }

    private fun formatIncomeRate(value: Double): String {
        val safeValue = value.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        if (safeValue >= 1000.0) return compactNumber(safeValue)
        val locale = if (isEnglish) java.util.Locale.US else java.util.Locale("ru", "RU")
        val pattern = if (safeValue < 10.0) "%.2f" else if (safeValue < 100.0) "%.1f" else "%.0f"
        return String.format(locale, pattern, safeValue)
    }

    private fun compactNumber(value: Double): String {
        if (!value.isFinite()) return "∞"
        val safe = value.coerceAtLeast(0.0)
        if (safe < 1000.0) return safe.roundToLong().toString()
        val units = arrayOf(
            "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No",
            "Dc", "Ud", "Dd", "Td", "Qad", "Qid", "Sxd", "Spd", "Ocd", "Nod",
            "Vg", "Uvg", "Dvg", "Tvg", "Qavg", "Qivg", "Sxvg", "Spvg", "Ocvg", "Novg"
        )
        var scaled = safe
        var unit = -1
        while (scaled >= 1000.0 && unit < units.lastIndex) {
            scaled /= 1000.0
            unit++
        }
        if (scaled >= 1000.0) return String.format(java.util.Locale.US, "%.2e", safe)
        val digits = if (scaled >= 100.0) 0 else if (scaled >= 10.0) 1 else 2
        return String.format(java.util.Locale.US, "%." + digits + "f", scaled) + units[unit]
    }

    private fun maxMana(): Double = 100.0 + manaCapacityLevel * 20.0
    private fun manaRegenPerSecond(): Double = 1.0 + manaRegenLevel * 0.25
    private fun strikeManaCost(): Double = 25.0
    private fun shieldManaCost(): Double = 20.0
    private fun healManaCost(): Double = 30.0

    private fun spendMana(amount: Double): Boolean {
        if (mana + 0.0001 < amount) {
            Unit
            return false
        }
        mana = (mana - amount).coerceAtLeast(0.0)
        return true
    }

    private fun addManaUpgrade(body: LinearLayout, capacity: Boolean) {
        fun currentLevel() = if (capacity) manaCapacityLevel else manaRegenLevel
        fun currentCost() = (120.0 * 1.65.pow(currentLevel().toDouble())).coerceAtMost(1_000_000_000.0).roundToInt()
        fun description(): String {
            val level = currentLevel()
            val title = if (capacity) {
                if (isEnglish) "MANA CAPACITY · LV. $level" else "ЗАПАС МАНЫ · УР. $level"
            } else {
                if (isEnglish) "MANA REGEN · LV. $level" else "РЕГЕНЕРАЦИЯ МАНЫ · УР. $level"
            }
            val effect = if (capacity) {
                if (isEnglish) "Maximum mana: ${maxMana().toInt()} → ${(maxMana()+20).toInt()} (+20)." else "Максимум маны: ${maxMana().toInt()} → ${(maxMana()+20).toInt()} (+20)."
            } else {
                if (isEnglish) "Regeneration: ${"%.2f".format(manaRegenPerSecond())} → ${"%.2f".format(manaRegenPerSecond()+.25)} mana/sec." else "Восстановление: ${"%.2f".format(manaRegenPerSecond())} → ${"%.2f".format(manaRegenPerSecond()+.25)} маны/с."
            }
            return title + " · " + effect
        }
        val descriptionView = TextView(this).apply {
            text = description()
            textSize = 12f; setTextColor(Color.rgb(174,193,229)); setPadding(0, dp(8), 0, dp(3))
        }
        body.addView(descriptionView)
        val upgradeButton = makeButton("", false).apply { isEnabled = true; alpha = 1f }
        fun updateButton() {
            upgradeButton.text = (if (isEnglish) "UPGRADE · " else "УЛУЧШИТЬ · ") + compactNumber(currentCost().toDouble()) + (if (isEnglish) " GOLD" else " ЗОЛОТА")
        }
        updateButton()
        upgradeButton.setOnClickListener {
            val cost = currentCost()
            if (coins >= cost) {
                coins -= cost.toDouble()
                if (capacity) {
                    manaCapacityLevel++
                    mana = (mana + 20.0).coerceAtMost(maxMana())
                } else manaRegenLevel++
                saveGame()
                descriptionView.text = description()
                updateButton()
                heroPageManaTextView?.text = (if (isEnglish) "MANA " else "МАНА ") + mana.toInt() + "/" + maxMana().toInt()
                heroPageManaBar?.max = maxMana().toInt().coerceAtLeast(1)
                heroPageManaBar?.progress = mana.toInt()
                refreshUi()
            }
        }
        body.addView(upgradeButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(3) })
    }

    private fun saveBossProgress() {
        getSharedPreferences("save", MODE_PRIVATE).edit()
            .putInt("bossWins", bossWins)
            .putInt("bossHpStage", bossWins)
            .putString("bossHpLeftDouble", bossHpLeft.toString())
            .putString("bossHpMaxDouble", bossHpMax.toString())
            .putString("bossHpLegacyFraction", bossHpLegacyFraction.toString())
            .apply()
    }

    private fun saveGame() {
        lastSaveTimestamp = System.currentTimeMillis()
        val prefs = getSharedPreferences("save", MODE_PRIVATE)
        prefs.edit()
            .putString("board", board.indices.filter { board[it] > 0 }.joinToString(",") { i -> "$i:${board[i]}" })
            .putLong("coinsMilli", (coins * 1000).coerceAtMost(Long.MAX_VALUE.toDouble()).toLong())
            .putString("coinsExact", coins.toString())
            .putLong("adIncomeBoostUntil", adIncomeBoostUntil)
            .putBoolean("adBossRewardBoostPending", adBossRewardBoostPending)
            .putInt("reincarnationPoints", reincarnationPoints)
            .putLong("reincarnationMultiplierMilli", (reincarnationMultiplier * 1000.0).toLong())
            .putInt("incomeLevel", incomeLevel)
            .putInt("damageLevel", damageLevel)
            .putInt("speedLevel", speedLevel)
            .putInt("bossWins", bossWins)
            .putInt("bossHpStage", bossWins)
            .putString("bossHpLeftDouble", bossHpLeft.toString())
            .putString("bossHpMaxDouble", bossHpMax.toString())
            .putString("bossHpLegacyFraction", bossHpLegacyFraction.toString())
            .putLong("manaMilli", (mana * 1000.0).toLong())
            .putInt("manaCapacityLevel", manaCapacityLevel).putInt("manaRegenLevel", manaRegenLevel)
            .putLong("lastManaTimestamp", lastManaTimestamp)
            .putInt("heroHp", heroHp).putInt("heroLevel", heroLevel).putLong("heroXpLong", heroXp)
            .putInt("heroVitalityLevel", heroVitalityLevel).putInt("heroPowerLevel", heroPowerLevel)
            .putInt("heroArmorLevel", heroArmorLevel).putInt("heroVampirismLevel", heroVampirismLevel)
            .putInt("heroCritDamageLevel", heroCritDamageLevel).putInt("heroCritChanceLevel", heroCritChanceLevel)
            .putString("artifacts", artifactInventory.joinToString(";") { it.id.toString() + "," + it.rarity + "," + it.kind + "," + it.value + "," + it.type })
            .putString("equippedArtifacts", equippedArtifactIds.joinToString(","))
            .putInt("artifactSlotCount", artifactSlotCount)
            .putInt("maxSwordTier", maxSwordTier)
            .putInt("heroSkillStrike", heroSkillStrike).putInt("heroSkillShield", heroSkillShield).putInt("heroSkillHeal", heroSkillHeal)
            .putString("swordEnhancements", swordEnhancements.joinToString(","))
            .putString("shopPurchaseCounts", shopPurchaseCounts.joinToString(","))
            .putLong("spawnElapsed", spawnElapsed)
            .putInt("boardSize", 5)
            .putBoolean("isEnglish", isEnglish)
            .putString("language", languageCode)
            .apply()
    }

    private fun applyOfflineManaRegen(now: Long = System.currentTimeMillis()) {
        val offlineSeconds = ((now - lastManaTimestamp).coerceAtLeast(0L) / 1000.0).coerceAtMost(86400.0)
        mana = (mana + manaRegenPerSecond() * offlineSeconds).coerceAtMost(maxMana())
        lastManaTimestamp = now
    }

    private fun loadGame() {
        val prefs = getSharedPreferences("save", MODE_PRIVATE)
        languageCode = prefs.getString("language", if (prefs.getBoolean("isEnglish", false)) "en" else "ru") ?: "ru"
        if (languageCode !in setOf("ru", "en")) languageCode = if (prefs.getBoolean("isEnglish", false)) "en" else "ru"
        isEnglish = languageCode == "en"
        val savedCoins = prefs.getString("coinsExact", null)?.toDoubleOrNull()
            ?: (prefs.getLong("coinsMilli", 40000L) / 1000.0)
        coins = if (savedCoins.isFinite()) savedCoins.coerceAtLeast(0.0) else 40.0
        adIncomeBoostUntil = prefs.getLong("adIncomeBoostUntil", 0L).coerceAtLeast(0L)
        adBossRewardBoostPending = prefs.getBoolean("adBossRewardBoostPending", false)
        reincarnationPoints = prefs.getInt("reincarnationPoints", 0).coerceIn(0, 1_000_000_000)
        reincarnationMultiplier = (prefs.getLong("reincarnationMultiplierMilli", 1000L) / 1000.0).coerceIn(1.0, 1_000_000_000.0)
        incomeLevel = prefs.getInt("incomeLevel", 0).coerceIn(0, 1_000_000)
        damageLevel = prefs.getInt("damageLevel", 0).coerceIn(0, 1_000_000)
        speedLevel = prefs.getInt("speedLevel", 0).coerceIn(0, 1_000_000)
        bossWins = prefs.getInt("bossWins", 0).coerceIn(0, 100_000)
        bossHpStage = prefs.getInt("bossHpStage", -1)
        if (bossHpStage == bossWins) {
            val savedDoubleHp = prefs.getString("bossHpLeftDouble", null)?.toDoubleOrNull()
            val savedLegacyFraction = prefs.getString("bossHpLegacyFraction", null)?.toDoubleOrNull()
            if (savedDoubleHp != null) {
                bossHpLeft = savedDoubleHp
                bossHpMax = prefs.getString("bossHpMaxDouble", null)?.toDoubleOrNull() ?: -1.0
                bossHpLegacyFraction = savedLegacyFraction?.takeIf { it in 0.0..1.0 } ?: -1.0
            } else {
                val legacyHp = prefs.getInt("bossHpLeft", -1).toDouble()
                val legacyMaximum = (120.0 * 2.0.pow(bossWins.toDouble())).coerceAtMost(1_000_000_000.0)
                bossHpLegacyFraction = if (legacyHp > 0.0 && legacyMaximum > 0.0)
                    (legacyHp / legacyMaximum).coerceIn(0.0, 1.0) else -1.0
                bossHpLeft = -1.0
                bossHpMax = -1.0
            }
        } else {
            bossHpLeft = -1.0
            bossHpMax = -1.0
            bossHpLegacyFraction = -1.0
        }
        manaCapacityLevel = prefs.getInt("manaCapacityLevel", 0).coerceIn(0, 1_000_000)
        manaRegenLevel = prefs.getInt("manaRegenLevel", 0).coerceIn(0, 1_000_000)
        mana = (prefs.getLong("manaMilli", 100000L) / 1000.0).coerceIn(0.0, maxMana())
        lastManaTimestamp = prefs.getLong("lastManaTimestamp", System.currentTimeMillis())
        applyOfflineManaRegen()
        heroVitalityLevel = prefs.getInt("heroVitalityLevel", 0).coerceIn(0, 1_000_000)
        heroPowerLevel = prefs.getInt("heroPowerLevel", 0).coerceIn(0, 1_000_000)
        heroArmorLevel = prefs.getInt("heroArmorLevel", 0).coerceIn(0, 1_000_000)
        heroVampirismLevel = prefs.getInt("heroVampirismLevel", 0).coerceIn(0, 1_000_000)
        heroCritDamageLevel = prefs.getInt("heroCritDamageLevel", 0).coerceIn(0, 1_000_000)
        heroCritChanceLevel = prefs.getInt("heroCritChanceLevel", 0).coerceIn(0, 1_000_000)
        artifactInventory.clear()
        prefs.getString("artifacts", null)?.split(";")?.forEach { token ->
            val parts = token.split(",")
            if (parts.size >= 4) {
                val id = parts[0].toLongOrNull()
                val value = parts[3].toIntOrNull()
                val type = if (parts.size >= 5) parts[4] else "RING"
                if (id != null && value != null) {
                    val migratedKind = if (parts[2] == "VAMPIRISM") "ARMOR" else parts[2]
                    artifactInventory.add(Artifact(id, parts[1], migratedKind, value, type))
                }
            }
        }
        artifactSlotCount = prefs.getInt("artifactSlotCount", 3).coerceIn(3, 5)
        maxSwordTier = prefs.getInt("maxSwordTier", 30).coerceIn(30, 1000)
        equippedArtifactIds.clear()
        prefs.getString("equippedArtifacts", null)?.split(",")?.mapNotNull { it.toLongOrNull() }?.take(artifactSlotCount)?.forEach { equippedArtifactIds.add(it) }
        heroSkillStrike = prefs.getInt("heroSkillStrike", 0).coerceIn(0, 1_000_000)
        heroSkillShield = prefs.getInt("heroSkillShield", 0).coerceIn(0, 1_000_000)
        heroSkillHeal = prefs.getInt("heroSkillHeal", 0).coerceIn(0, 1_000_000)
        prefs.getString("swordEnhancements", null)?.split(",")?.forEachIndexed { index, value ->
            if (index in swordEnhancements.indices) swordEnhancements[index] = value.toIntOrNull()?.coerceIn(0, 1_000_000) ?: 0
        }
        shopPurchaseCounts.fill(0)
        prefs.getString("shopPurchaseCounts", null)?.split(",")?.forEachIndexed { index, value ->
            if (index in shopPurchaseCounts.indices) shopPurchaseCounts[index] = value.toIntOrNull()?.coerceIn(0, 1_000_000) ?: 0
        }
        heroLevel = prefs.getInt("heroLevel", 1).coerceIn(1, 1_000_000)
        heroXp = prefs.getLong("heroXpLong", prefs.getInt("heroXp", 0).toLong()).coerceIn(0L, Long.MAX_VALUE / 2L)
        heroHp = prefs.getInt("heroHp", 100).coerceIn(0, heroMaxHp())
        spawnElapsed = prefs.getLong("spawnElapsed", 0L).coerceIn(0L, spawnIntervalMs())
        val saved = prefs.getString("board", null)
        if (saved == null) {
            board[12] = 1; board[13] = 1
        } else {
            val previousSize = prefs.getInt("boardSize", 7)
            val parsed = saved.split(",").mapNotNull { token ->
                val p = token.split(":")
                if (p.size != 2) null else {
                    val oldIndex = p[0].toIntOrNull()
                    val tier = p[1].toIntOrNull()
                    if (oldIndex == null || tier == null || tier <= 0) null else oldIndex to tier.coerceAtMost(maxSwordTier)
                }
            }
            if (previousSize == 7) {
                // A 7x7 save may contain more swords than fit on the new board.
                // Keep the 25 highest-tier swords so the most valuable progress survives.
                parsed.sortedByDescending { it.second }.take(25).forEachIndexed { index, entry ->
                    board[index] = entry.second
                }
            } else {
                parsed.forEach { entry ->
                    if (entry.first in board.indices) board[entry.first] = entry.second
                }
            }
            if (board.none { it > 0 }) { board[12] = 1; board[13] = 1 }
        }
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        if (::boardCells.isInitialized) boardCells.forEach { it.setAnimationEnabled(false) }
        bossView?.pauseAnimation()
        arsenalPreviewView?.onPause()
        saveGame()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::goldStat.isInitialized) {
            val now = System.currentTimeMillis()
            applyOfflineManaRegen(now)
            lastTick = now
            if (::boardCells.isInitialized) boardCells.forEach { it.setAnimationEnabled(true) }
            bossView?.resumeAnimation()
            arsenalPreviewView?.onResume()
            refreshUi()
            saveGame()
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, 1000)
        }
    }

    override fun onDestroy() {
        isActivityDestroyed = true
        rewardedAd?.setAdEventListener(null)
        rewardedAd = null
        rewardedAdLoader?.cancelLoading()
        rewardedAdLoader = null
        handler.removeCallbacks(tick)
        bossView?.pauseAnimation()
        arsenalPreviewView?.onPause()
        GameAudio.release()
        super.onDestroy()
    }
}