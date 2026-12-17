package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SaveSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotName: String = "Main Expedition",
    val islandId: String = "emerald_jungle",
    val dayCount: Long = 1L,
    val timeOfDay: Double = 8.5,
    val weather: String = WeatherType.CLEAR.name,
    val health: Double = 100.0,
    val hunger: Double = 94.0,
    val thirst: Double = 92.0,
    val stamina: Double = 100.0,
    val level: Long = 1L,
    val xp: Long = 0L,
    val coins: Long = 80L,
    val equippedWeaponId: String = "survival_knife",
    val activePetId: String = "",
    val activeVehicleId: String = "",
    val activeBoatId: String = "wooden_raft",
    val activeCompanionIds: List<String> = emptyList(),
    val unlockedIslands: List<String> = listOf("emerald_jungle"),
    val unlockedWeapons: List<String> = listOf("survival_knife", "recurve_bow"),
    val unlockedVehicles: List<String> = emptyList(),
    val unlockedBoats: List<String> = listOf("wooden_raft"),
    val completedMissions: List<String> = emptyList(),
    val resources: Map<String, Any> = emptyMap(),
    val weaponLevels: Map<String, Any> = emptyMap(),
    val vehicleStatus: Map<String, Any> = emptyMap(),
    val boatStatus: Map<String, Any> = emptyMap(),
    val companions: Map<String, Any> = emptyMap(),
    val pets: Map<String, Any> = emptyMap(),
    val buildings: Map<String, Any> = emptyMap(),
    val activeMissionId: String = "m_001",
    val activeMissionProgress: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpeditionLobby(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val roomCode: String = "",
    val islandId: String = "emerald_jungle",
    val missionTitle: String = "",
    val status: String = "waiting",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val readyUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun SaveSlot.toGameState(): GameState {
    val parsedWeather = enumValues<WeatherType>().firstOrNull { it.name == weather } ?: WeatherType.CLEAR

    val resMap = resources.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
    val wLevels = weaponLevels.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 1 }
    val bLevels = buildings.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 1 }

    val parsedVehicles = vehicleStatus.mapNotNull { (k, raw) ->
        val m = raw as? Map<*, *> ?: return@mapNotNull null
        k to TransportState(
            condition = (m["condition"] as? Number)?.toInt() ?: 100,
            fuel = (m["fuel"] as? Number)?.toInt() ?: 100,
            repaired = (m["repaired"] as? Boolean) ?: false,
            upgradeLevel = (m["upgradeLevel"] as? Number)?.toInt() ?: 1,
            paintIndex = (m["paintIndex"] as? Number)?.toInt() ?: 0
        )
    }.toMap()

    val parsedBoats = boatStatus.mapNotNull { (k, raw) ->
        val m = raw as? Map<*, *> ?: return@mapNotNull null
        k to TransportState(
            condition = (m["hull"] as? Number)?.toInt() ?: (m["condition"] as? Number)?.toInt() ?: 100,
            fuel = (m["fuel"] as? Number)?.toInt() ?: 100,
            repaired = (m["repaired"] as? Boolean) ?: true,
            upgradeLevel = (m["upgradeLevel"] as? Number)?.toInt() ?: 1,
            paintIndex = (m["paintIndex"] as? Number)?.toInt() ?: 0
        )
    }.toMap()

    val parsedCompanions = companions.mapNotNull { (k, raw) ->
        val m = raw as? Map<*, *> ?: return@mapNotNull null
        val taskStr = m["task"] as? String ?: "IDLE"
        val parsedTask = enumValues<CompanionTask>().firstOrNull { it.name == taskStr } ?: CompanionTask.IDLE
        k to CompanionState(
            friendship = (m["friendship"] as? Number)?.toInt() ?: 0,
            recruited = (m["recruited"] as? Boolean) ?: false,
            task = parsedTask
        )
    }.toMap()

    val parsedPets = pets.mapNotNull { (k, raw) ->
        val m = raw as? Map<*, *> ?: return@mapNotNull null
        val cmdStr = m["command"] as? String ?: "FOLLOW"
        val parsedCmd = enumValues<PetCommand>().firstOrNull { it.name == cmdStr } ?: PetCommand.FOLLOW
        k to PetState(
            customName = m["name"] as? String ?: WorldCatalog.petById(k)?.defaultName ?: "Companion",
            tamed = (m["tamed"] as? Boolean) ?: false,
            hunger = (m["hunger"] as? Number)?.toInt() ?: 85,
            happiness = (m["happiness"] as? Number)?.toInt() ?: 85,
            level = (m["level"] as? Number)?.toInt() ?: 1,
            command = parsedCmd
        )
    }.toMap()

    val shelterLv = bLevels["shelter"] ?: 1
    return GameState(
        slotId = id.ifBlank { "slot_main" },
        slotName = slotName.ifBlank { "Main Expedition" },
        islandId = islandId.ifBlank { "emerald_jungle" },
        dayCount = dayCount.toInt().coerceAtLeast(1),
        timeOfDay = timeOfDay.toFloat().coerceIn(0f, 24f),
        weather = parsedWeather,
        health = health.toFloat().coerceIn(0f, 200f),
        maxHealth = 100f + (shelterLv - 1) * 15f,
        hunger = hunger.toFloat().coerceIn(0f, 100f),
        thirst = thirst.toFloat().coerceIn(0f, 100f),
        stamina = stamina.toFloat().coerceIn(0f, 100f),
        level = level.toInt().coerceAtLeast(1),
        xp = xp.toInt().coerceAtLeast(0),
        coins = coins.toInt().coerceAtLeast(0),
        equippedWeaponId = equippedWeaponId.ifBlank { "survival_knife" },
        activePetId = activePetId,
        activeVehicleId = activeVehicleId,
        activeBoatId = activeBoatId.ifBlank { "wooden_raft" },
        activeCompanionIds = activeCompanionIds.take(4),
        unlockedIslands = unlockedIslands.ifEmpty { listOf("emerald_jungle") }.take(12),
        unlockedWeapons = unlockedWeapons.ifEmpty { listOf("survival_knife") }.take(20),
        weaponLevels = wLevels.ifEmpty { mapOf("survival_knife" to 1) },
        unlockedVehicles = unlockedVehicles.take(12),
        vehicleStatus = parsedVehicles,
        unlockedBoats = unlockedBoats.ifEmpty { listOf("wooden_raft") }.take(12),
        boatStatus = parsedBoats.ifEmpty { mapOf("wooden_raft" to TransportState(100, 100, true)) },
        resources = resMap.ifEmpty { GameState().resources },
        companions = parsedCompanions,
        pets = parsedPets,
        buildings = bLevels.ifEmpty { mapOf("shelter" to 1) },
        completedMissions = completedMissions.take(250),
        activeMissionId = activeMissionId.ifBlank { "m_001" },
        activeMissionProgress = activeMissionProgress.toInt().coerceAtLeast(0)
    )
}

fun GameState.toFirestoreWriteMap(userId: String, includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any>(
        "slotName" to slotName.take(50).ifBlank { "Main Expedition" },
        "islandId" to islandId.take(40).ifBlank { "emerald_jungle" },
        "dayCount" to dayCount.coerceIn(1, 99999),
        "timeOfDay" to timeOfDay.toDouble().coerceIn(0.0, 24.0),
        "weather" to weather.name,
        "health" to health.toDouble().coerceIn(0.0, 200.0),
        "hunger" to hunger.toDouble().coerceIn(0.0, 100.0),
        "thirst" to thirst.toDouble().coerceIn(0.0, 100.0),
        "stamina" to stamina.toDouble().coerceIn(0.0, 100.0),
        "level" to level.coerceIn(1, 100),
        "xp" to xp.coerceAtLeast(0),
        "coins" to coins.coerceAtLeast(0),
        "equippedWeaponId" to equippedWeaponId.take(40).ifBlank { "survival_knife" },
        "activePetId" to activePetId.take(40),
        "activeVehicleId" to activeVehicleId.take(40),
        "activeBoatId" to activeBoatId.take(40).ifBlank { "wooden_raft" },
        "activeCompanionIds" to activeCompanionIds.take(4),
        "unlockedIslands" to unlockedIslands.ifEmpty { listOf("emerald_jungle") }.take(12),
        "unlockedWeapons" to unlockedWeapons.ifEmpty { listOf("survival_knife") }.take(20),
        "unlockedVehicles" to unlockedVehicles.take(12),
        "unlockedBoats" to unlockedBoats.take(12),
        "completedMissions" to completedMissions.take(250),
        "resources" to resources.entries.take(25).associate { it.key to it.value },
        "weaponLevels" to weaponLevels.entries.take(20).associate { it.key to it.value },
        "vehicleStatus" to vehicleStatus.entries.take(12).associate { (k, v) ->
            k to mapOf(
                "condition" to v.condition,
                "fuel" to v.fuel,
                "repaired" to v.repaired,
                "upgradeLevel" to v.upgradeLevel,
                "paintIndex" to v.paintIndex
            )
        },
        "boatStatus" to boatStatus.entries.take(12).associate { (k, v) ->
            k to mapOf(
                "hull" to v.condition,
                "fuel" to v.fuel,
                "repaired" to v.repaired,
                "upgradeLevel" to v.upgradeLevel,
                "paintIndex" to v.paintIndex
            )
        },
        "companions" to companions.entries.take(12).associate { (k, v) ->
            k to mapOf(
                "friendship" to v.friendship,
                "recruited" to v.recruited,
                "task" to v.task.name
            )
        },
        "pets" to pets.entries.take(12).associate { (k, v) ->
            k to mapOf(
                "name" to v.customName.ifBlank { WorldCatalog.petById(k)?.defaultName ?: "Pet" },
                "tamed" to v.tamed,
                "hunger" to v.hunger,
                "happiness" to v.happiness,
                "level" to v.level,
                "command" to v.command.name
            )
        },
        "buildings" to buildings.entries.take(20).associate { it.key to it.value },
        "activeMissionId" to activeMissionId.take(50),
        "activeMissionProgress" to activeMissionProgress.coerceAtLeast(0),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) {
        map["userId"] = userId
        map["createdAt"] = FieldValue.serverTimestamp()
    }
    return map
}
