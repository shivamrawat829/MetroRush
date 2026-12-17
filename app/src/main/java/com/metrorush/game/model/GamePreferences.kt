package com.metrorush.game.model

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object GamePreferences {
    const val FIRST_LEVEL = 7
    const val MAX_LEVEL = 50

    private const val PREFS_NAME = "metro_rush_game_prefs"
    private const val KEY_CLEARED_LEVELS = "cleared_levels"
    private const val KEY_HIGHEST_UNLOCKED = "highest_unlocked"
    private const val KEY_METRO_COINS = "metro_coins"
    private const val KEY_TRANSIT_TOKENS = "transit_tokens"
    private const val KEY_TICKETS = "tickets"
    private const val KEY_UPGRADE_PREFIX = "upgrade_"
    private const val KEY_EQUIPPED_TRAIN = "equipped_train"
    private const val KEY_UNLOCKED_TRAINS = "unlocked_trains"

    private var prefs: SharedPreferences? = null

    var highestUnlockedLevel = mutableIntStateOf(7)
        private set

    var clearedLevels = mutableStateOf<Set<Int>>(emptySet())
        private set

    var metroCoins = mutableIntStateOf(0)
        private set

    var transitTokens = mutableIntStateOf(0)
        private set

    var tickets = mutableIntStateOf(5)
        private set

    var maxTickets = mutableIntStateOf(5)
        private set

    var equippedTrain = mutableStateOf("cobalt")
        private set

    var unlockedTrains = mutableStateOf<Set<String>>(setOf("cobalt"))
        private set

    // Reactive trigger for upgrade changes
    var upgradesVersion = mutableIntStateOf(0)
        private set

    private val upgradeLevelsMap = mutableMapOf(
        "turnstiles" to 1,
        "signal_tower" to 1,
        "concourse_clock" to 1,
        "canopy_roof" to 1
    )

    fun init(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val hasExistingPrefs = prefs?.contains(KEY_HIGHEST_UNLOCKED) == true
        if (hasExistingPrefs) {
            loadFromPrefs()
        } else {
            // First time or after re-install: attempt restore from persistent external backup
            val restored = restoreFromPersistentBackup()
            if (!restored) {
                loadFromPrefs()
            }
        }
        saveToPersistentBackup()
    }

    private fun loadFromPrefs() {
        val p = prefs ?: return
        highestUnlockedLevel.intValue = p.getInt(KEY_HIGHEST_UNLOCKED, 7)
        metroCoins.intValue = p.getInt(KEY_METRO_COINS, 0)
        transitTokens.intValue = p.getInt(KEY_TRANSIT_TOKENS, 0)
        tickets.intValue = p.getInt(KEY_TICKETS, 5)
        equippedTrain.value = p.getString(KEY_EQUIPPED_TRAIN, "cobalt") ?: "cobalt"

        val trainSet = p.getStringSet(KEY_UNLOCKED_TRAINS, setOf("cobalt")) ?: setOf("cobalt")
        unlockedTrains.value = trainSet

        val set = p.getStringSet(KEY_CLEARED_LEVELS, emptySet()) ?: emptySet()
        clearedLevels.value = set.mapNotNull { it.toIntOrNull() }.toSet()

        val maxCleared = clearedLevels.value.maxOrNull() ?: 0
        if (maxCleared >= FIRST_LEVEL) {
            highestUnlockedLevel.intValue = minOf(MAX_LEVEL, maxOf(highestUnlockedLevel.intValue, maxCleared + 1))
        }

        listOf("turnstiles", "signal_tower", "concourse_clock", "canopy_roof").forEach { id ->
            upgradeLevelsMap[id] = p.getInt(KEY_UPGRADE_PREFIX + id, 1)
        }
        maxTickets.intValue = 5 + (upgradeLevelsMap["canopy_roof"]!! - 1)
        upgradesVersion.intValue++
    }

    private fun saveToPrefs() {
        val p = prefs ?: return
        p.edit().apply {
            putInt(KEY_HIGHEST_UNLOCKED, highestUnlockedLevel.intValue)
            putInt(KEY_METRO_COINS, metroCoins.intValue)
            putInt(KEY_TRANSIT_TOKENS, transitTokens.intValue)
            putInt(KEY_TICKETS, tickets.intValue)
            putString(KEY_EQUIPPED_TRAIN, equippedTrain.value)
            putStringSet(KEY_UNLOCKED_TRAINS, unlockedTrains.value)
            putStringSet(KEY_CLEARED_LEVELS, clearedLevels.value.map { it.toString() }.toSet())
            upgradeLevelsMap.forEach { (k, v) ->
                putInt(KEY_UPGRADE_PREFIX + k, v)
            }
            apply()
        }
    }

    fun markLevelCleared(levelId: Int) {
        val newCleared = clearedLevels.value + levelId
        clearedLevels.value = newCleared

        val nextLevel = minOf(MAX_LEVEL, maxOf(highestUnlockedLevel.intValue, levelId + 1))
        highestUnlockedLevel.intValue = nextLevel

        // Earn rewards (boosted by Station turnstiles and equipped Golden train)
        val earnedCoins = (350 * getCoinMultiplier() * getTrainCoinBonus()).toInt()
        metroCoins.intValue += earnedCoins
        transitTokens.intValue += 1

        saveToPrefs()
        saveToPersistentBackup()
    }

    fun isLevelCleared(levelId: Int): Boolean = levelId in clearedLevels.value

    fun isLevelUnlocked(levelId: Int): Boolean = levelId <= highestUnlockedLevel.intValue

    const val SOLUTION_ANIMATION_COST = 250
    const val INSTANT_CLEAR_COST = 500
    const val BOOSTER_SWAP_TOKEN_COST = 1
    const val BOOSTER_EXPRESS_COIN_COST = 150
    const val BOOSTER_MOVES_COIN_COST = 100
    const val MAX_BOOSTERS_PER_MATCH = 4

    fun canAffordSwapBooster(): Boolean = transitTokens.intValue >= BOOSTER_SWAP_TOKEN_COST

    fun payForSwapBooster(): Boolean {
        if (transitTokens.intValue < BOOSTER_SWAP_TOKEN_COST) return false
        transitTokens.intValue -= BOOSTER_SWAP_TOKEN_COST
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun canAffordExpressBooster(): Boolean = metroCoins.intValue >= BOOSTER_EXPRESS_COIN_COST

    fun payForExpressBooster(): Boolean {
        if (metroCoins.intValue < BOOSTER_EXPRESS_COIN_COST) return false
        metroCoins.intValue -= BOOSTER_EXPRESS_COIN_COST
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun canAffordMovesBooster(): Boolean = metroCoins.intValue >= BOOSTER_MOVES_COIN_COST

    fun payForMovesBooster(): Boolean {
        if (metroCoins.intValue < BOOSTER_MOVES_COIN_COST) return false
        metroCoins.intValue -= BOOSTER_MOVES_COIN_COST
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun canAffordSolutionAnimation(): Boolean = metroCoins.intValue >= SOLUTION_ANIMATION_COST

    fun canAffordInstantClear(): Boolean = metroCoins.intValue >= INSTANT_CLEAR_COST

    fun payForSolutionAnimation(): Boolean {
        if (metroCoins.intValue < SOLUTION_ANIMATION_COST) return false
        metroCoins.intValue -= SOLUTION_ANIMATION_COST
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun payForInstantClear(): Boolean {
        if (metroCoins.intValue < INSTANT_CLEAR_COST) return false
        metroCoins.intValue -= INSTANT_CLEAR_COST
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun getCurrentActiveLevel(): Int {
        for (lvl in FIRST_LEVEL..MAX_LEVEL) {
            if (isLevelUnlocked(lvl) && !isLevelCleared(lvl)) {
                return lvl
            }
        }
        return minOf(MAX_LEVEL, highestUnlockedLevel.intValue)
    }

    fun getTotalStars(): Int = clearedLevels.value.size * 3

    fun getUpgradeLevel(id: String): Int = upgradeLevelsMap[id] ?: 1

    fun getStartingBonusMoves(): Int = (getUpgradeLevel("signal_tower") - 1)

    fun getCoinMultiplier(): Float = 1.0f + (getUpgradeLevel("turnstiles") - 1) * 0.15f

    fun getClockBonusTime(): Int = (getUpgradeLevel("concourse_clock") - 1) * 5

    fun getStationUpgrades(): List<StationUpgradeInfo> {
        // Read version to ensure recomposition
        @Suppress("UNUSED_VARIABLE")
        val ver = upgradesVersion.intValue

        return listOf(
            createUpgradeInfo(
                id = "turnstiles",
                name = "Automated Fare Gates",
                basePerk = "+15% Metro Coins earned on all cleared routes",
                baseCost = 300,
                costMult = 1.5f,
                maxLevel = 5
            ),
            createUpgradeInfo(
                id = "signal_tower",
                name = "Signal Dispatch Tower",
                basePerk = "+1 bonus starting move in all district puzzle lines",
                baseCost = 450,
                costMult = 1.7f,
                maxLevel = 5
            ),
            createUpgradeInfo(
                id = "concourse_clock",
                name = "Grand Concourse Clock",
                basePerk = "+5s extra countdown time on all Rush Hour lines",
                baseCost = 350,
                costMult = 1.5f,
                maxLevel = 5
            ),
            createUpgradeInfo(
                id = "canopy_roof",
                name = "Platform Weather Canopy",
                basePerk = "+1 maximum Commuter Ticket capacity",
                baseCost = 500,
                costMult = 1.6f,
                maxLevel = 5
            )
        )
    }

    private fun createUpgradeInfo(
        id: String,
        name: String,
        basePerk: String,
        baseCost: Int,
        costMult: Float,
        maxLevel: Int
    ): StationUpgradeInfo {
        val lvl = getUpgradeLevel(id)
        val isMax = lvl >= maxLevel
        val cost = if (isMax) 0 else (baseCost * Math.pow(costMult.toDouble(), (lvl - 1).toDouble())).toInt()

        return StationUpgradeInfo(
            id = id,
            name = name,
            perk = basePerk,
            currentLevel = lvl,
            maxLevel = maxLevel,
            upgradeCost = cost,
            isMaxLevel = isMax
        )
    }

    fun canUpgradeStation(id: String): Boolean {
        val info = getStationUpgrades().firstOrNull { it.id == id } ?: return false
        return !info.isMaxLevel && metroCoins.intValue >= info.upgradeCost
    }

    fun upgradeStation(id: String): Boolean {
        val info = getStationUpgrades().firstOrNull { it.id == id } ?: return false
        if (info.isMaxLevel || metroCoins.intValue < info.upgradeCost) return false

        metroCoins.intValue -= info.upgradeCost
        val newLevel = info.currentLevel + 1
        upgradeLevelsMap[id] = newLevel

        if (id == "canopy_roof") {
            maxTickets.intValue = 5 + (newLevel - 1)
            tickets.intValue = minOf(maxTickets.intValue, tickets.intValue + 1)
        }

        upgradesVersion.intValue++
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun getTrains(): List<TrainInfo> {
        val equipped = equippedTrain.value
        val unlocked = unlockedTrains.value

        return listOf(
            TrainInfo(
                id = "cobalt",
                name = "Cobalt Express",
                perk = "Standard Fleet Engine (Balanced baseline)",
                color = com.metrorush.game.ui.theme.LineCobalt,
                tokenCost = 0,
                isUnlocked = true,
                isEquipped = equipped == "cobalt"
            ),
            TrainInfo(
                id = "orange",
                name = "Orange Sprinter",
                perk = "+2 bonus starting moves on all district lines",
                color = com.metrorush.game.ui.theme.LineTangerine,
                tokenCost = 2,
                isUnlocked = "orange" in unlocked,
                isEquipped = equipped == "orange"
            ),
            TrainInfo(
                id = "emerald",
                name = "Emerald Eco-Tram",
                perk = "+3 bonus starting moves & +20% Metro Coins",
                color = com.metrorush.game.ui.theme.LineEmerald,
                tokenCost = 3,
                isUnlocked = "emerald" in unlocked,
                isEquipped = equipped == "emerald"
            ),
            TrainInfo(
                id = "golden",
                name = "Golden Metro Master",
                perk = "+4 bonus starting moves & +40% Metro Coins",
                color = androidx.compose.ui.graphics.Color(0xFFD97706),
                tokenCost = 5,
                isUnlocked = "golden" in unlocked,
                isEquipped = equipped == "golden"
            ),
            TrainInfo(
                id = "crimson",
                name = "Crimson Bullet",
                perk = "+5 bonus starting moves & +15s on Rush timers",
                color = com.metrorush.game.ui.theme.LineCrimson,
                tokenCost = 8,
                isUnlocked = "crimson" in unlocked,
                isEquipped = equipped == "crimson"
            )
        )
    }

    fun getEquippedTrainInfo(): TrainInfo {
        return getTrains().firstOrNull { it.isEquipped } ?: getTrains().first()
    }

    fun unlockTrain(id: String): Boolean {
        val train = getTrains().firstOrNull { it.id == id } ?: return false
        if (train.isUnlocked || transitTokens.intValue < train.tokenCost) return false

        transitTokens.intValue -= train.tokenCost
        unlockedTrains.value = unlockedTrains.value + id
        equippedTrain.value = id

        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    fun equipTrain(id: String): Boolean {
        if (id !in unlockedTrains.value) return false
        equippedTrain.value = id
        saveToPrefs()
        saveToPersistentBackup()
        return true
    }

    @Suppress("UNUSED_PARAMETER")
    fun getTrainBonusMoves(quotaBlue: Int = 0, quotaOrange: Int = 0, quotaGreen: Int = 0): Int {
        return when (equippedTrain.value) {
            "cobalt" -> 0
            "orange" -> 2
            "emerald" -> 3
            "golden" -> 4
            "crimson" -> 5
            else -> 0
        }
    }

    fun getTrainCoinBonus(): Float {
        return when (equippedTrain.value) {
            "emerald" -> 1.20f
            "golden" -> 1.40f
            "crimson" -> 1.25f
            else -> 1.0f
        }
    }

    fun getTrainTimeBonus(): Int {
        return when (equippedTrain.value) {
            "crimson" -> 15
            else -> 0
        }
    }

    // --- Persistent Backup (survives app uninstall & reinstall) ---

    private fun getBackupFile(): File? {
        return try {
            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val metroDir = File(docsDir, "MetroRush")
            if (!metroDir.exists()) metroDir.mkdirs()
            File(metroDir, "metrorush_save_backup.json")
        } catch (e: Exception) {
            null
        }
    }

    private fun saveToPersistentBackup() {
        try {
            val file = getBackupFile() ?: return
            val json = JSONObject()
            json.put("highestUnlockedLevel", highestUnlockedLevel.intValue)
            json.put("metroCoins", metroCoins.intValue)
            json.put("transitTokens", transitTokens.intValue)
            json.put("tickets", tickets.intValue)
            json.put("equippedTrain", equippedTrain.value)

            val trainArr = JSONArray()
            unlockedTrains.value.forEach { trainArr.put(it) }
            json.put("unlockedTrains", trainArr)

            val arr = JSONArray()
            clearedLevels.value.forEach { arr.put(it) }
            json.put("clearedLevels", arr)

            val upObj = JSONObject()
            upgradeLevelsMap.forEach { (k, v) -> upObj.put(k, v) }
            json.put("upgrades", upObj)

            file.writeText(json.toString())
        } catch (e: Exception) {
            // Ignore storage permission or IO exceptions gracefully
        }
    }

    private fun restoreFromPersistentBackup(): Boolean {
        try {
            val file = getBackupFile() ?: return false
            if (!file.exists()) return false

            val text = file.readText()
            if (text.isBlank()) return false

            val json = JSONObject(text)
            highestUnlockedLevel.intValue = json.optInt("highestUnlockedLevel", 7)
            metroCoins.intValue = json.optInt("metroCoins", 1420)
            transitTokens.intValue = json.optInt("transitTokens", 3)
            tickets.intValue = json.optInt("tickets", 5)
            equippedTrain.value = json.optString("equippedTrain", "cobalt")

            val trainArr = json.optJSONArray("unlockedTrains")
            if (trainArr != null) {
                val trainSet = mutableSetOf<String>()
                for (i in 0 until trainArr.length()) {
                    trainSet.add(trainArr.getString(i))
                }
                unlockedTrains.value = trainSet
            }

            val arr = json.optJSONArray("clearedLevels")
            if (arr != null) {
                val set = mutableSetOf<Int>()
                for (i in 0 until arr.length()) {
                    set.add(arr.getInt(i))
                }
                clearedLevels.value = set

                val maxCleared = set.maxOrNull() ?: 0
                if (maxCleared >= FIRST_LEVEL) {
                    highestUnlockedLevel.intValue = minOf(MAX_LEVEL, maxOf(highestUnlockedLevel.intValue, maxCleared + 1))
                }
            }

            val upObj = json.optJSONObject("upgrades")
            if (upObj != null) {
                upObj.keys().forEach { k ->
                    upgradeLevelsMap[k] = upObj.getInt(k)
                }
            }

            maxTickets.intValue = 5 + (upgradeLevelsMap["canopy_roof"]!! - 1)
            upgradesVersion.intValue++
            saveToPrefs()
            return true
        } catch (e: Exception) {
            return false
        }
    }

    fun resetProgress() {
        clearedLevels.value = emptySet()
        highestUnlockedLevel.intValue = 7
        metroCoins.intValue = 0
        transitTokens.intValue = 0
        tickets.intValue = 5
        maxTickets.intValue = 5
        equippedTrain.value = "cobalt"
        unlockedTrains.value = setOf("cobalt")
        upgradeLevelsMap.keys.forEach { upgradeLevelsMap[it] = 1 }
        upgradesVersion.intValue++
        saveToPrefs()
        saveToPersistentBackup()
    }
}
