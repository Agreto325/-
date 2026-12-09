package com.cnw.infiniteswords

import kotlin.math.*
import kotlin.random.Random

/**
 * Deterministic offline boss generator.
 * Encounter number and player power determine difficulty; the same encounter
 * recreates the same boss after a save/load instead of rerolling every frame.
 */
data class BossBlueprint(
    val seed: Int,
    val archetype: Int,
    val biome: Int,
    val attackStyle: String,
    val nameRu: String,
    val nameEn: String,
    val dungeonRu: String,
    val dungeonEn: String,
    val eventRu: String,
    val eventEn: String,
    val eventDescriptionRu: String,
    val eventDescriptionEn: String,
    val hp: Double,
    val armor: Double,
    val reward: Double,
    val rewardMultiplier: Double,
    val attackMultiplier: Double,
    val attackRatio: Double
)

object BossGenerator {
    private val prefixesRu = arrayOf(
        "ДРЕВНИЙ", "ОБСИДИАНОВЫЙ", "ПРОКЛЯТЫЙ", "ПЛАМЕННЫЙ", "ЛЕДЯНОЙ",
        "ЗАБЫТЫЙ", "ЗВЁЗДНЫЙ", "БЕЗДНЫЙ", "КРОВАВЫЙ", "РУНИЧЕСКИЙ",
        "ПРИЗРАЧНЫЙ", "КОЛОССАЛЬНЫЙ", "ПЕПЕЛЬНЫЙ", "ГРОЗОВОЙ", "ИСКАЖЁННЫЙ"
    )
    private val prefixesEn = arrayOf(
        "ANCIENT", "OBSIDIAN", "CURSED", "INFERNAL", "FROSTBOUND",
        "FORGOTTEN", "ASTRAL", "ABYSSAL", "BLOODFORGED", "RUNED",
        "SPECTRAL", "COLOSSAL", "ASHEN", "STORMBORN", "TWISTED"
    )
    private val creaturesRu = arrayOf(
        "ГОЛЕМ", "ЗМЕЙ", "ТИТАН", "ДРАКОН", "ПОЖИРАТЕЛЬ",
        "ХРАНИТЕЛЬ", "МАНТИКОРА", "ГИДРА", "ФАНТОМ", "БЕГЕМОТ",
        "АРХОНТ", "СТРАЖ"
    )
    private val creaturesEn = arrayOf(
        "GOLEM", "WYRM", "TITAN", "DRAGON", "DEVOURER",
        "KEEPER", "MANTICORE", "HYDRA", "PHANTOM", "BEHEMOTH",
        "ARCHON", "WARDEN"
    )
    private val dungeonsRu = arrayOf(
        "ЗАТОНУВШИЕ КАТАКОМБЫ", "КРЕПОСТЬ ПЕПЛА", "ЛЕДЯНОЙ НЕКРОПОЛЬ",
        "ЗАЛЫ РАСКОЛОТОГО КРИСТАЛЛА", "БЕЗДОННЫЙ РАЗЛОМ", "ЗАБЫТЫЙ ЛЕС",
        "РУИНЫ СОЛНЕЧНОГО ХРАМА", "ОБСИДИАНОВАЯ ЦИТАДЕЛЬ"
    )
    private val dungeonsEn = arrayOf(
        "DROWNED CATACOMBS", "ASHEN FORTRESS", "FROST NECROPOLIS",
        "SHATTERED CRYSTAL HALLS", "ABYSSAL RIFT", "FORGOTTEN WILDS",
        "SUN TEMPLE RUINS", "OBSIDIAN CITADEL"
    )
    private data class Event(
        val ru: String, val en: String,
        val descRu: String, val descEn: String,
        val hp: Double, val armor: Double, val attack: Double, val reward: Double
    )
    private val events = arrayOf(
        Event("КРОВАВАЯ ЛУНА", "BLOOD MOON", "Босс наносит более сильные удары, награда увеличена.", "The boss hits harder; rewards are increased.", 1.06, 1.0, 1.24, 1.35),
        Event("ТАЙНАЯ БУРЯ", "ARCANE STORM", "Магические потоки укрепили защиту босса.", "Arcane currents have reinforced the boss.", 1.13, 1.28, 1.05, 1.18),
        Event("РАЗЛОМ ВРЕМЕНИ", "TIME RIFT", "Босс ускорен, но его награда выше.", "The boss is faster, but its reward is higher.", 1.04, 1.0, 1.18, 1.28),
        Event("ПРОБУЖДЕНИЕ СТРАЖА", "WARDEN AWAKENING", "Усилены здоровье и броня босса.", "The boss has increased health and armor.", 1.24, 1.2, 1.0, 1.22),
        Event("МЕТЕОРНЫЙ ДОЖДЬ", "METEOR SHOWER", "Арена нестабильна: каждый ответный удар опаснее.", "The arena is unstable: every counterattack is more dangerous.", 1.0, 1.0, 1.42, 1.16),
        Event("ЗОЛОТОЙ ПРИЛИВ", "GOLDEN TIDE", "Босс слабее обычного, но щедрее.", "The boss is weaker than usual, but more generous.", .88, .92, .9, 1.75),
        Event("ПЕЧАТЬ БЕЗДНЫ", "ABYSSAL SEAL", "Бездонная энергия усиливает все параметры.", "Abyssal energy strengthens every parameter.", 1.18, 1.14, 1.16, 1.3),
        Event("ТИШИНА РУИН", "SILENCE OF RUINS", "Защита ослаблена, зато босс бьёт точнее.", "Defense is weakened, but the boss strikes harder.", .96, .82, 1.28, 1.24)
    )
    private val attackStyles = arrayOf("SLAM", "SWEEP", "CHARGE", "BLAST", "DIVE", "TAIL", "ROAR", "RIFT", "CRUSH", "SPIKES")

    private fun safeProduct(a: Double, b: Double): Double {
        if (a <= 0.0 || b <= 0.0) return 0.0
        if (!a.isFinite() || !b.isFinite() || a > 1.0e280 / b) return 1.0e280
        return (a * b).coerceAtMost(1.0e280)
    }

    private fun growth(base: Double, exponent: Double): Double {
        val log = exponent * ln(base)
        return exp(log.coerceAtMost(640.0)).coerceAtMost(1.0e278)
    }

    fun generate(encounter: Int, playerPower: Double): BossBlueprint {
        val stage = encounter.coerceAtLeast(0)
        val seed = (0x4F1BBCDC.toLong() + stage.toLong() * 7919L).toInt()
        val random = Random(seed)
        val archetype = random.nextInt(12)
        val biome = random.nextInt(dungeonsRu.size)
        val event = events[random.nextInt(events.size)]
        val prefix = random.nextInt(prefixesRu.size)
        val creature = archetype
        val style = attackStyles[(archetype + random.nextInt(attackStyles.size)) % attackStyles.size]

        // Exponential + polynomial growth ensures boss health keeps scaling
        // well beyond 1B. Player-power scaling prevents trivial jumps after upgrades.
        val stageCurve = safeProduct(120.0, safeProduct(
            growth(1.52, stage.toDouble()),
            (1.0 + stage * .035).pow(2.0).coerceAtMost(1.0e20)
        ))
        val safePower = playerPower.takeIf { it.isFinite() && it > 0.0 }?.coerceAtMost(1.0e270) ?: 1.0
        val playerCurve = safeProduct(safePower, 4.0 + min(stage * .08, 48.0)) + stage * 80.0
        val variation = .94 + random.nextDouble() * .14
        var hp = max(stageCurve, playerCurve.coerceAtMost(1.0e280))
        hp = safeProduct(safeProduct(hp, event.hp), variation).coerceAtLeast(120.0)

        val armorBase = 3.0 + min(safeProduct(hp, .0004), safeProduct(safePower, .12) + stage * 1.5)
        val armor = safeProduct(armorBase, event.armor).coerceAtMost(hp * .25)
        val rewardCurve = safeProduct(100.0, growth(1.34, stage.toDouble()))
        val reward = safeProduct(safeProduct(rewardCurve, event.reward), .92 + random.nextDouble() * .16)
        val attackRatio = (.10 + min(stage * .0016, .28)) * event.attack
        val rewardMultiplier = 1.0
        val attackMultiplier = attackRatio.coerceIn(.08, .68)

        return BossBlueprint(
            seed = seed,
            archetype = archetype,
            biome = biome,
            attackStyle = style,
            nameRu = prefixesRu[prefix] + " " + creaturesRu[creature],
            nameEn = prefixesEn[prefix] + " " + creaturesEn[creature],
            dungeonRu = dungeonsRu[biome],
            dungeonEn = dungeonsEn[biome],
            eventRu = event.ru,
            eventEn = event.en,
            eventDescriptionRu = event.descRu,
            eventDescriptionEn = event.descEn,
            hp = hp,
            armor = armor,
            reward = reward,
            rewardMultiplier = rewardMultiplier,
            attackMultiplier = attackMultiplier,
            attackRatio = attackRatio.coerceIn(.08, .68)
        )
    }
}
