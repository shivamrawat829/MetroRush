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

    var metroCoins = mutableIntStateOf(1420)
        private set

    var transitTokens = mutableIntStateOf(3)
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
        metroCoins.intValue = p.getInt(KEY_METRO_COINS, 1420)
        transitTokens.intValue = p.getInt(KEY_TRANSIT_TOKENS, 3)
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
                basePerk = "+25% commuter satisfaction score on line completion",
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
                perk = "+2 bonus starting moves on Blue Line routes",
                color = com.metrorush.game.ui.theme.LineCobalt,
                tokenCost = 0,
                isUnlocked = true,
                isEquipped = equipped == "cobalt"
            ),
            TrainInfo(
                id = "orange",
                name = "Orange Sprinter",
                perk = "+2 bonus starting moves on Orange Line routes",
                color = com.metrorush.game.ui.theme.LineTangerine,
                tokenCost = 2,
                isUnlocked = "orange" in unlocked,
                isEquipped = equipped == "orange"
            ),
            TrainInfo(
                id = "emerald",
                name = "Emerald Eco-Tram",
                perk = "+2 bonus starting moves on Green Line routes",
                color = com.metrorush.game.ui.theme.LineEmerald,
                tokenCost = 3,
                isUnlocked = "emerald" in unlocked,
                isEquipped = equipped == "emerald"
            ),
            TrainInfo(
                id = "golden",
                name = "Golden Metro Master",
                perk = "+1 extra move and +25% Metro Coins on all routes",
                color = androidx.compose.ui.graphics.Color(0xFFD97706),
                tokenCost = 5,
                isUnlocked = "golden" in unlocked,
                isEquipped = equipped == "golden"
            )
        )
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

    fun getTrainBonusMoves(quotaBlue: Int, quotaOrange: Int, quotaGreen: Int): Int {
        return when (equippedTrain.value) {
            "cobalt" -> if (quotaBlue > 0) 2 else 0
            "orange" -> if (quotaOrange > 0) 2 else 0
            "emerald" -> if (quotaGreen > 0) 2 else 0
            "golden" -> 1
            else -> 0
        }
    }

    fun getTrainCoinBonus(): Float {
        return if (equippedTrain.value == "golden") 1.25f else 1.0f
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
        metroCoins.intValue = 1420
        transitTokens.intValue = 3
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
