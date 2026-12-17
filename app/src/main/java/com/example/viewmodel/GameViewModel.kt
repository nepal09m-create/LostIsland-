package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExpeditionRepository
import com.example.data.GameSaveRepository
import com.example.engine.EntityKind
import com.example.engine.InteractionPrompt
import com.example.engine.TravelMode
import com.example.engine.WorldEvent
import com.example.engine.WorldSimulation
import com.example.model.CompanionState
import com.example.model.CompanionTask
import com.example.model.ExpeditionLobby
import com.example.model.GameState
import com.example.model.MissionCatalog
import com.example.model.PetCommand
import com.example.model.PetState
import com.example.model.SaveSlot
import com.example.model.TransportState
import com.example.model.WeatherType
import com.example.model.WorldCatalog
import com.example.model.toGameState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

enum class ActiveModal {
    NONE,
    WORLD_MAP,
    TEAM_AND_PETS,
    ARSENAL_AND_GARAGE,
    BASE_CAMP,
    MISSIONS_AND_COOP,
    NPC_DIALOGUE,
    VOYAGE_EVENT
}

data class DialogueState(
    val companionId: String,
    val lineIndex: Int = 0
)

data class VoyageOutcome(
    val title: String,
    val summary: String,
    val rewardText: String
)

class GameViewModel(
    private val saveRepository: GameSaveRepository,
    private val expeditionRepository: ExpeditionRepository,
    val currentUserId: String,
    val playerDisplayName: String
) : ViewModel() {

    val simulation = WorldSimulation()

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _activeModal = MutableStateFlow(ActiveModal.NONE)
    val activeModal: StateFlow<ActiveModal> = _activeModal.asStateFlow()

    private val _dialogueState = MutableStateFlow<DialogueState?>(null)
    val dialogueState: StateFlow<DialogueState?> = _dialogueState.asStateFlow()

    private val _voyageOutcome = MutableStateFlow<VoyageOutcome?>(null)
    val voyageOutcome: StateFlow<VoyageOutcome?> = _voyageOutcome.asStateFlow()

    private val _nearestPrompt = MutableStateFlow<InteractionPrompt?>(null)
    val nearestPrompt: StateFlow<InteractionPrompt?> = _nearestPrompt.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _saveStatus = MutableStateFlow("Cloud Ready")
    val saveStatus: StateFlow<String> = _saveStatus.asStateFlow()

    private val tickLock = Any()
    @Volatile private var hasAutoLoadedInitialSave = false
    @Volatile private var isSavingCloud = false
    private var vitalsAccumulatorSec = 0f
    private var weatherAccumulatorSec = 0f
    private var autoSaveAccumulatorSec = 0f

    val saveSlots: StateFlow<CloudUiState<List<SaveSlot>>> = saveRepository.observeSaveSlots(currentUserId)
        .map<List<SaveSlot>, CloudUiState<List<SaveSlot>>> { slots ->
            if (!hasAutoLoadedInitialSave) {
                hasAutoLoadedInitialSave = true
                slots.firstOrNull()?.let { latest ->
                    val loaded = latest.toGameState()
                    _gameState.value = loaded
                    simulation.loadIsland(loaded.islandId, loaded)
                }
            }
            CloudUiState.Success(slots)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing cloud saves", root)
            emit(CloudUiState.Error(root.message ?: "Unable to sync cloud saves"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), CloudUiState.Loading)

    val openExpeditions: StateFlow<CloudUiState<List<ExpeditionLobby>>> = expeditionRepository.observeOpenExpeditions()
        .map<List<ExpeditionLobby>, CloudUiState<List<ExpeditionLobby>>> { CloudUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(CloudUiState.Error((fsErr ?: error).message ?: "Unable to load open lobbies"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), CloudUiState.Loading)

    val myExpeditions: StateFlow<CloudUiState<List<ExpeditionLobby>>> = expeditionRepository.observeMyExpeditions(currentUserId)
        .map<List<ExpeditionLobby>, CloudUiState<List<ExpeditionLobby>>> { CloudUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(CloudUiState.Error((fsErr ?: error).message ?: "Unable to load your squad lobbies"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), CloudUiState.Loading)

    fun openModal(modal: ActiveModal) {
        _activeModal.value = modal
    }

    fun closeModal() {
        _activeModal.value = ActiveModal.NONE
        _dialogueState.value = null
        _voyageOutcome.value = null
    }

    fun dismissToast() {
        _toastMessage.value = null
    }

    private fun postNotice(msg: String) {
        _toastMessage.value = msg
    }

    // Called from GLWorldRenderer thread or Main thread; dispatches lightweight state updates safely
    fun onWorldTick(dt: Float, events: List<WorldEvent>) {
        val prompt = simulation.nearestPrompt
        if (_nearestPrompt.value != prompt) {
            _nearestPrompt.value = prompt
        }

        val elapsed: Float
        val triggerWeather: Boolean
        val triggerAutoSave: Boolean
        synchronized(tickLock) {
            vitalsAccumulatorSec += dt
            weatherAccumulatorSec += dt
            autoSaveAccumulatorSec += dt
            elapsed = if (vitalsAccumulatorSec >= 1.0f) {
                val e = vitalsAccumulatorSec
                vitalsAccumulatorSec = 0f
                e
            } else 0f
            triggerWeather = if (weatherAccumulatorSec >= 35f) {
                weatherAccumulatorSec = 0f
                true
            } else false
            triggerAutoSave = if (autoSaveAccumulatorSec >= 45f) {
                autoSaveAccumulatorSec = 0f
                true
            } else false
        }

        if (events.isNotEmpty() || elapsed > 0f) {

            _gameState.update { st ->
                var next = st
                if (elapsed > 0f) {
                    // Advance 24h cycle (1 real min ~ 2.5 game hours)
                    var newTime = st.timeOfDay + elapsed * 0.042f
                    var newDay = st.dayCount
                    if (newTime >= 24f) {
                        newTime -= 24f
                        newDay += 1
                    }
                    val hungerDrain = elapsed * 0.09f
                    val thirstDrain = elapsed * 0.13f
                    val staminaDelta = if (simulation.sprinting && simulation.playerSpeed > 1f) -elapsed * 12f else elapsed * 9f
                    val medicRegen = if (st.activeCompanionIds.contains("aris_chen")) elapsed * 0.8f else 0f
                    val campRegen = if (simulation.travelMode == TravelMode.ON_FOOT && simulation.playerSpeed < 0.5f && st.buildings.containsKey("shelter")) elapsed * 0.35f else 0f

                    val newHunger = (st.hunger - hungerDrain).coerceIn(0f, 100f)
                    val newThirst = (st.thirst - thirstDrain).coerceIn(0f, 100f)
                    val starvationPenalty = if (newHunger <= 1f || newThirst <= 1f) elapsed * 1.2f else 0f
                    val newHealth = (st.health + medicRegen + campRegen - starvationPenalty).coerceIn(0f, st.maxHealth)

                    val newO2 = if (simulation.travelMode == TravelMode.DIVING) {
                        val drain = if (st.activePetId == "otter_reef") elapsed * 4f else elapsed * 8f
                        (st.oxygen - drain).coerceIn(0f, 100f)
                    } else {
                        (st.oxygen + elapsed * 18f).coerceIn(0f, 100f)
                    }

                    next = st.copy(
                        dayCount = newDay,
                        timeOfDay = newTime,
                        hunger = newHunger,
                        thirst = newThirst,
                        stamina = (st.stamina + staminaDelta).coerceIn(0f, 100f),
                        oxygen = newO2,
                        health = newHealth
                    )
                }

                // Apply discrete world events
                for (ev in events) {
                    when (ev.type) {
                        "GATHER" -> {
                            next = addResourceToState(next, ev.resourceKey, ev.amount)
                            next = advanceMission(next, "GATHER", 1)
                            postNotice(ev.message)
                        }
                        "HUNT" -> {
                            next = addResourceToState(next, ev.resourceKey, ev.amount)
                            next = addXpAndCoins(next, 25, 12)
                            next = advanceMission(next, "HUNT", 1)
                            next = advanceMission(next, "DEFEND", 1)
                            postNotice(ev.message)
                        }
                        "DAMAGE_PLAYER" -> {
                            val hp = (next.health - ev.floatVal).coerceAtLeast(0f)
                            if (hp <= 0f) {
                                // Respawn at camp safely without losing unlocked progression
                                simulation.playerX = 0f
                                simulation.playerZ = 18f
                                simulation.travelMode = TravelMode.ON_FOOT
                                next = next.copy(health = next.maxHealth * 0.75f, hunger = 70f, thirst = 70f)
                                postNotice("Medevac to camp! Recovering by the campfire.")
                            } else {
                                next = next.copy(health = hp)
                            }
                        }
                        "PET_ALERT" -> postNotice(ev.message)
                    }
                }
                next
            }
        }

        // Dynamic Weather shifts every ~35s
        if (triggerWeather) {
            val island = WorldCatalog.islandById(_gameState.value.islandId)
            val roll = Random.nextFloat()
            val newWeather = when {
                island.biome == com.example.model.BiomeType.VOLCANIC_CALDERA && roll < 0.45f -> WeatherType.ASH
                island.biome == com.example.model.BiomeType.ABANDONED_ATOLL && roll < 0.45f -> WeatherType.FOG
                roll < 0.22f -> WeatherType.STORM
                roll < 0.50f -> WeatherType.RAIN
                else -> WeatherType.CLEAR
            }
            _gameState.update { it.copy(weather = newWeather) }
        }

        // Auto-save to Firestore every ~45s after initial load settles
        if (triggerAutoSave && hasAutoLoadedInitialSave) {
            saveCurrentToCloud(silent = true)
        }
    }

    fun attackPressed() {
        val events = simulation.triggerPlayerAttack(_gameState.value)
        if (events.isNotEmpty()) {
            onWorldTick(0.01f, events)
        }
    }

    fun cycleWeapon() {
        _gameState.update { st ->
            val list = st.unlockedWeapons.ifEmpty { listOf("survival_knife") }
            val idx = list.indexOf(st.equippedWeaponId)
            val nextId = list[(idx + 1) % list.size]
            val w = WorldCatalog.weaponById(nextId)
            postNotice("Equipped: ${w.name}")
            st.copy(equippedWeaponId = nextId)
        }
    }

    fun cyclePetCommand() {
        _gameState.update { st ->
            val petId = st.activePetId
            val petState = st.pets[petId] ?: return@update st
            val values = PetCommand.entries
            val nextCmd = values[(petState.command.ordinal + 1) % values.size]
            val updatedPets = st.pets.toMutableMap().apply {
                put(petId, petState.copy(command = nextCmd))
            }
            postNotice("${petState.customName}: ${nextCmd.label}")
            st.copy(pets = updatedPets)
        }
    }

    fun interactWithNearest() {
        if (simulation.travelMode != TravelMode.ON_FOOT) {
            // Dismount vehicle/boat/aircraft or surface from diving
            simulation.travelMode = TravelMode.ON_FOOT
            simulation.playerY = max(0f, simulation.terrainHeight(_gameState.value.islandId, simulation.playerX, simulation.playerZ))
            postNotice("Dismounted on foot")
            return
        }

        val prompt = simulation.nearestPrompt ?: run {
            postNotice("Move closer to a resource, friend, pet, boat, or bunker")
            return
        }

        when (prompt.kind) {
            EntityKind.TREE, EntityKind.ROCK, EntityKind.CRATE, EntityKind.BERRY_BUSH -> {
                val yield = simulation.consumeEntity(prompt.entityId)
                if (yield != null) {
                    _gameState.update { st ->
                        val next = addResourceToState(st, yield.first, yield.second)
                        advanceMission(addXpAndCoins(next, 12, 4), "GATHER", 1)
                    }
                    postNotice("Collected +${yield.second} ${yield.first.replaceFirstChar { it.uppercase() }}")
                }
            }
            EntityKind.CAMPFIRE -> {
                _gameState.update { st ->
                    val nextTime = (st.timeOfDay + 6f) % 24f
                    val nextDay = if (st.timeOfDay + 6f >= 24f) st.dayCount + 1 else st.dayCount
                    st.copy(
                        timeOfDay = nextTime,
                        dayCount = nextDay,
                        health = st.maxHealth,
                        stamina = 100f,
                        hunger = (st.hunger + 15f).coerceAtMost(100f),
                        thirst = (st.thirst + 15f).coerceAtMost(100f)
                    )
                }
                postNotice("Rested by the campfire. Health & stamina restored!")
            }
            EntityKind.NPC_SURVIVOR -> {
                val compId = prompt.subId
                _gameState.update { st ->
                    val existing = st.companions[compId] ?: CompanionState(friendship = 20)
                    val updated = st.companions.toMutableMap().apply {
                        put(compId, existing.copy(friendship = (existing.friendship + 10).coerceAtMost(100)))
                    }
                    advanceMission(st.copy(companions = updated), "TALK", 1)
                }
                _dialogueState.value = DialogueState(compId, 0)
                _activeModal.value = ActiveModal.NPC_DIALOGUE
            }
            EntityKind.WILD_PET -> {
                tamePet(prompt.subId)
                simulation.consumeEntity(prompt.entityId)
            }
            EntityKind.DOCKED_BOAT, EntityKind.DOCK -> {
                _activeModal.value = ActiveModal.WORLD_MAP
            }
            EntityKind.PARKED_VEHICLE -> {
                boardVehicle(prompt.subId)
            }
            EntityKind.FISHING_SPOT -> {
                performFishing()
            }
            EntityKind.PEARL_DIVE -> {
                performUnderwaterDive()
                simulation.consumeEntity(prompt.entityId)
            }
            EntityKind.SHIPWRECK -> {
                simulation.consumeEntity(prompt.entityId)
                _gameState.update { st ->
                    var next = addResourceToState(st, "scrap", 6)
                    next = addResourceToState(next, "relics", 2)
                    next = addXpAndCoins(next, 45, 35)
                    advanceMission(next, "SAIL", 1)
                }
                postNotice("Salvaged Shipwreck: +6 Scrap, +2 Relics, +35 Credits!")
            }
            EntityKind.BUNKER -> {
                _gameState.update { st ->
                    var next = addResourceToState(st, "scrap", 5)
                    next = addResourceToState(next, "ore", 4)
                    next = addResourceToState(next, "relics", 2)
                    next = addXpAndCoins(next, 60, 40)
                    advanceMission(next, "EXPLORE", 1)
                }
                postNotice("Explored Secret Bunker! Recovered intel, +4 Ore & +2 Relics!")
            }
            else -> Unit
        }
    }

    fun boardVehicle(vehicleId: String) {
        val veh = WorldCatalog.vehicleById(vehicleId) ?: return
        _gameState.update { it.copy(activeVehicleId = vehicleId) }
        simulation.travelMode = if (veh.kind == "AIR") TravelMode.AIRCRAFT else TravelMode.VEHICLE
        closeModal()
        postNotice("Operating ${veh.name}")
    }

    fun sailBoatIn3D(boatId: String) {
        _gameState.update { it.copy(activeBoatId = boatId) }
        simulation.playerX = -10f
        simulation.playerZ = 42f
        simulation.travelMode = TravelMode.BOAT
        closeModal()
        val boat = WorldCatalog.boatById(boatId)
        postNotice("Sailing ${boat.name} on open water!")
    }

    fun performFishing() {
        val caught = Random.nextInt(1, 4)
        _gameState.update { st ->
            var next = addResourceToState(st, "fish", caught)
            next = addXpAndCoins(next, 18, 8)
            advanceMission(next, "SAIL", 1)
        }
        postNotice("Caught $caught Fresh Fish!")
    }

    fun performUnderwaterDive() {
        _gameState.update { st ->
            var next = addResourceToState(st, "relics", 2)
            next = addResourceToState(next, "ore", 3)
            next = addXpAndCoins(next, 35, 28)
            advanceMission(next, "EXPLORE", 1)
        }
        postNotice("Underwater Dive: Found 2 Ocean Pearls/Relics & 3 Ore!")
    }

    fun consumeSurvivalSupply(resourceKey: String) {
        _gameState.update { st ->
            val count = st.resources[resourceKey] ?: 0
            if (count <= 0) {
                postNotice("No $resourceKey left!")
                return@update st
            }
            val newRes = st.resources.toMutableMap().apply { put(resourceKey, count - 1) }
            when (resourceKey) {
                "berries" -> st.copy(resources = newRes, hunger = (st.hunger + 18f).coerceAtMost(100f), thirst = (st.thirst + 6f).coerceAtMost(100f))
                "meat", "fish" -> st.copy(resources = newRes, hunger = (st.hunger + 34f).coerceAtMost(100f), health = (st.health + 12f).coerceAtMost(st.maxHealth))
                "water" -> st.copy(resources = newRes, thirst = (st.thirst + 38f).coerceAtMost(100f), stamina = (st.stamina + 20f).coerceAtMost(100f))
                "herbs" -> st.copy(resources = newRes, health = (st.health + 32f).coerceAtMost(st.maxHealth))
                else -> st
            }
        }
    }

    fun runOceanVoyage(targetIslandId: String, activity: String) {
        val st = _gameState.value
        val boat = WorldCatalog.boatById(st.activeBoatId)
        val boatStatus = st.boatStatus[boat.id] ?: TransportState(boat.maxHull, 100, true)
        val storm = st.weather == WeatherType.STORM
        val stormDmg = if (storm) ((1f - boat.stormResistance) * 28f).toInt().coerceAtLeast(3) else 4
        val newHull = (boatStatus.condition - stormDmg).coerceAtLeast(10)
        val fuelCost = if (boat.id == "wooden_raft" || boat.id == "sailboat") 0 else 10
        val newFuel = (boatStatus.fuel - fuelCost).coerceAtLeast(0)

        var rewardMsg = ""
        _gameState.update { cur ->
            var next = cur
            val updatedBoats = cur.boatStatus.toMutableMap().apply {
                put(boat.id, boatStatus.copy(condition = newHull, fuel = newFuel))
            }
            next = next.copy(boatStatus = updatedBoats)

            when (activity) {
                "TRAVEL" -> {
                    val island = WorldCatalog.islandById(targetIslandId)
                    if (!cur.unlockedIslands.contains(targetIslandId)) {
                        if (cur.coins < island.unlockCostCoins) {
                            postNotice("Need ${island.unlockCostCoins} Credits to chart ${island.name}")
                            return@update cur
                        }
                        next = next.copy(
                            coins = cur.coins - island.unlockCostCoins,
                            unlockedIslands = (cur.unlockedIslands + targetIslandId).distinct()
                        )
                    }
                    next = next.copy(islandId = targetIslandId)
                    simulation.loadIsland(targetIslandId, next)
                    rewardMsg = "Arrived at ${island.name} aboard ${boat.name}."
                }
                "FISHING" -> {
                    val fish = Random.nextInt(3, 7)
                    next = addResourceToState(next, "fish", fish)
                    next = addXpAndCoins(next, 30, 15)
                    next = advanceMission(next, "SAIL", 1)
                    rewardMsg = "+$fish Fish, +15 Credits, +30 XP"
                }
                "DIVE" -> {
                    val relics = Random.nextInt(2, 4)
                    next = addResourceToState(next, "relics", relics)
                    next = addResourceToState(next, "scrap", 4)
                    next = addXpAndCoins(next, 45, 40)
                    next = advanceMission(next, "EXPLORE", 1)
                    rewardMsg = "+$relics Ancient Relics, +4 Scrap, +40 Credits"
                }
                "RESCUE" -> {
                    next = addResourceToState(next, "scrap", 5)
                    next = addResourceToState(next, "herbs", 3)
                    next = addXpAndCoins(next, 60, 55)
                    next = advanceMission(next, "SAIL", 1)
                    rewardMsg = "Rescued stranded survivor! +55 Credits, +5 Scrap, +3 Herbs"
                }
            }
            next
        }

        if (activity == "TRAVEL") {
            closeModal()
            postNotice(rewardMsg.ifBlank { "Voyage complete!" })
        } else {
            _voyageOutcome.value = VoyageOutcome(
                title = if (storm) "Stormy Seas Voyage" else "Open Ocean Expedition",
                summary = "Sailed aboard ${boat.name}. Hull integrity: $newHull% | Fuel: $newFuel%",
                rewardText = rewardMsg
            )
            _activeModal.value = ActiveModal.VOYAGE_EVENT
        }
    }

    fun openCompanionDialogue(companionId: String) {
        _dialogueState.value = DialogueState(companionId, 0)
        _activeModal.value = ActiveModal.NPC_DIALOGUE
    }

    // Companion Actions
    fun advanceDialogue() {
        val dlg = _dialogueState.value ?: return
        val comp = WorldCatalog.companionById(dlg.companionId) ?: return
        val nextIdx = (dlg.lineIndex + 1) % comp.dialogueLines.size
        _dialogueState.value = dlg.copy(lineIndex = nextIdx)
    }

    fun giftCompanion(companionId: String) {
        val comp = WorldCatalog.companionById(companionId) ?: return
        _gameState.update { st ->
            val have = st.resources[comp.giftResource] ?: 0
            if (have < 2) {
                postNotice("Need 2 ${comp.giftResource} to help ${comp.name}")
                return@update st
            }
            val newRes = st.resources.toMutableMap().apply { put(comp.giftResource, have - 2) }
            val existing = st.companions[companionId] ?: CompanionState()
            val updatedComp = st.companions.toMutableMap().apply {
                put(companionId, existing.copy(friendship = (existing.friendship + 25).coerceAtMost(100), recruited = true))
            }
            postNotice("${comp.name} Friendship +25! Ready to join your squad.")
            advanceMission(st.copy(resources = newRes, companions = updatedComp), "TALK", 1)
        }
    }

    fun toggleCompanionSquad(companionId: String) {
        _gameState.update { st ->
            val compState = st.companions[companionId] ?: CompanionState(friendship = 20, recruited = true)
            val currentSquad = st.activeCompanionIds.toMutableList()
            if (currentSquad.contains(companionId)) {
                currentSquad.remove(companionId)
                val map = st.companions.toMutableMap().apply {
                    put(companionId, compState.copy(recruited = true, task = CompanionTask.IDLE))
                }
                val next = st.copy(activeCompanionIds = currentSquad, companions = map)
                simulation.syncSquadAndPet(next)
                next
            } else {
                if (currentSquad.size >= 3) {
                    postNotice("Active 3D squad supports up to 3 companions")
                    return@update st
                }
                currentSquad.add(companionId)
                val map = st.companions.toMutableMap().apply {
                    put(companionId, compState.copy(recruited = true, task = CompanionTask.SQUAD))
                }
                val next = st.copy(activeCompanionIds = currentSquad, companions = map)
                simulation.syncSquadAndPet(next)
                postNotice("${WorldCatalog.companionById(companionId)?.name} joined your active squad!")
                next
            }
        }
    }

    fun assignCompanionTask(companionId: String, task: CompanionTask) {
        _gameState.update { st ->
            val compState = st.companions[companionId] ?: CompanionState(friendship = 25, recruited = true)
            val newSquad = if (task == CompanionTask.SQUAD) {
                (st.activeCompanionIds + companionId).distinct().take(3)
            } else {
                st.activeCompanionIds.filter { it != companionId }
            }
            val map = st.companions.toMutableMap().apply {
                put(companionId, compState.copy(recruited = true, task = task))
            }
            val next = st.copy(activeCompanionIds = newSquad, companions = map)
            simulation.syncSquadAndPet(next)
            next
        }
    }

    fun collectCompanionWork() {
        _gameState.update { st ->
            var next = st
            var collected = 0
            st.companions.forEach { (_, cs) ->
                if (cs.recruited) {
                    when (cs.task) {
                        CompanionTask.GATHER -> { next = addResourceToState(next, "wood", 4); next = addResourceToState(next, "stone", 2); collected++ }
                        CompanionTask.HUNT -> { next = addResourceToState(next, "meat", 3); collected++ }
                        CompanionTask.FARM -> { next = addResourceToState(next, "berries", 4); next = addResourceToState(next, "herbs", 2); collected++ }
                        CompanionTask.REPAIR -> { next = addResourceToState(next, "scrap", 3); collected++ }
                        CompanionTask.GUARD -> { next = addXpAndCoins(next, 15, 12); collected++ }
                        else -> Unit
                    }
                }
            }
            if (collected > 0) postNotice("Collected supplies from $collected working companions!")
            else postNotice("Assign recruited friends to Gather, Hunt, Farm, or Repair first")
            next
        }
    }

    // Pet Actions
    fun tamePet(petId: String) {
        val def = WorldCatalog.petById(petId) ?: return
        _gameState.update { st ->
            val existing = st.pets[petId]
            if (existing?.tamed == true) return@update st
            val updated = st.pets.toMutableMap().apply {
                put(petId, PetState(customName = def.defaultName, tamed = true, hunger = 90, happiness = 95, level = 1, command = PetCommand.FOLLOW))
            }
            val next = advanceMission(
                st.copy(pets = updated, activePetId = st.activePetId.ifBlank { petId }),
                "TAME", 1
            )
            simulation.syncSquadAndPet(next)
            postNotice("Tamed ${def.defaultName} (${def.species})!")
            next
        }
    }

    fun setActivePet(petId: String) {
        _gameState.update { st ->
            val next = st.copy(activePetId = petId)
            simulation.syncSquadAndPet(next)
            next
        }
    }

    fun setPetCommand(petId: String, command: PetCommand) {
        _gameState.update { st ->
            val ps = st.pets[petId] ?: return@update st
            val updated = st.pets.toMutableMap().apply { put(petId, ps.copy(command = command)) }
            val next = st.copy(activePetId = petId, pets = updated)
            simulation.syncSquadAndPet(next)
            postNotice("${ps.customName}: ${command.label}")
            next
        }
    }

    fun equipWeapon(weaponId: String) {
        val w = WorldCatalog.weaponById(weaponId)
        _gameState.update { st ->
            if (!st.unlockedWeapons.contains(weaponId)) return@update st
            postNotice("Equipped ${w.name}")
            st.copy(equippedWeaponId = weaponId)
        }
    }

    fun renamePet(petId: String, newName: String) {
        val clean = newName.trim().take(24)
        if (clean.isBlank()) return
        _gameState.update { st ->
            val ps = st.pets[petId] ?: return@update st
            val updated = st.pets.toMutableMap().apply { put(petId, ps.copy(customName = clean)) }
            val next = st.copy(pets = updated)
            simulation.syncSquadAndPet(next)
            next
        }
    }

    fun feedOrTrainPet(petId: String, train: Boolean) {
        val def = WorldCatalog.petById(petId) ?: return
        _gameState.update { st ->
            val ps = st.pets[petId] ?: return@update st
            if (train) {
                if (st.coins < 25) {
                    postNotice("Need 25 Credits for pet training")
                    return@update st
                }
                val updated = st.pets.toMutableMap().apply {
                    put(petId, ps.copy(level = (ps.level + 1).coerceAtMost(10), happiness = (ps.happiness + 10).coerceAtMost(100)))
                }
                postNotice("${ps.customName} trained to Lv.${(ps.level + 1).coerceAtMost(10)}!")
                st.copy(coins = st.coins - 25, pets = updated)
            } else {
                val foodCount = st.resources[def.favoriteFood] ?: 0
                if (foodCount < 1) {
                    postNotice("Need 1 ${def.favoriteFood} to feed ${ps.customName}")
                    return@update st
                }
                val newRes = st.resources.toMutableMap().apply { put(def.favoriteFood, foodCount - 1) }
                val updated = st.pets.toMutableMap().apply {
                    put(petId, ps.copy(hunger = (ps.hunger + 25).coerceAtMost(100), happiness = (ps.happiness + 20).coerceAtMost(100)))
                }
                postNotice("Fed ${ps.customName}!")
                st.copy(resources = newRes, pets = updated)
            }
        }
    }

    // Weapons, Vehicles, Boats, Base Buildings
    fun craftOrUpgradeWeapon(weaponId: String) {
        val w = WorldCatalog.weaponById(weaponId)
        _gameState.update { st ->
            val owned = st.unlockedWeapons.contains(weaponId)
            val cost = if (owned) mapOf("scrap" to 4, "ore" to 3) else w.craftCost
            if (!hasResources(st, cost)) {
                postNotice("Missing resources: ${formatCost(cost)}")
                return@update st
            }
            val nextRes = deductResources(st, cost)
            val curLv = st.weaponLevels[weaponId] ?: 1
            val newLevels = st.weaponLevels.toMutableMap().apply {
                put(weaponId, if (owned) (curLv + 1).coerceAtMost(10) else 1)
            }
            val next = advanceMission(
                st.copy(
                    resources = nextRes,
                    unlockedWeapons = (st.unlockedWeapons + weaponId).distinct(),
                    weaponLevels = newLevels,
                    equippedWeaponId = weaponId
                ),
                "CRAFT", 1
            )
            postNotice(if (owned) "Upgraded ${w.name} to Lv.${newLevels[weaponId]}" else "Crafted & Equipped ${w.name}!")
            next
        }
    }

    fun upgradeArmor() {
        _gameState.update { st ->
            if (st.armorTier >= 4) {
                postNotice("Tactical Armor already at Max Tier 4")
                return@update st
            }
            val cost = mapOf("scrap" to 6 + st.armorTier * 4, "ore" to 4 + st.armorTier * 3)
            if (!hasResources(st, cost)) {
                postNotice("Need ${formatCost(cost)} for Armor Tier ${st.armorTier + 1}")
                return@update st
            }
            val nextRes = deductResources(st, cost)
            postNotice("Upgraded Armor & Helmet to Tier ${st.armorTier + 1}!")
            st.copy(resources = nextRes, armorTier = st.armorTier + 1)
        }
    }

    fun unlockOrRepairVehicle(vehicleId: String) {
        val v = WorldCatalog.vehicleById(vehicleId) ?: return
        _gameState.update { st ->
            val owned = st.unlockedVehicles.contains(vehicleId)
            val cost = if (owned) mapOf("scrap" to 4, "fuel" to 2) else v.repairCost
            if (!hasResources(st, cost)) {
                postNotice("Need ${formatCost(cost)} for ${v.name}")
                return@update st
            }
            val nextRes = deductResources(st, cost)
            val statusMap = st.vehicleStatus.toMutableMap().apply {
                put(vehicleId, TransportState(100, 100, true))
            }
            val next = advanceMission(
                st.copy(
                    resources = nextRes,
                    unlockedVehicles = (st.unlockedVehicles + vehicleId).distinct(),
                    vehicleStatus = statusMap,
                    activeVehicleId = vehicleId
                ),
                "CRAFT", 1
            )
            simulation.loadIsland(next.islandId, next)
            postNotice(if (owned) "Repaired & Refueled ${v.name}!" else "Unlocked ${v.name}! Deploy or board at camp.")
            next
        }
    }

    fun buildOrRepairBoat(boatId: String) {
        val b = WorldCatalog.boatById(boatId)
        _gameState.update { st ->
            val owned = st.unlockedBoats.contains(boatId)
            val cost = if (owned) mapOf("wood" to 4, "scrap" to 3) else b.buildCost
            if (!hasResources(st, cost)) {
                postNotice("Need ${formatCost(cost)} for ${b.name}")
                return@update st
            }
            val nextRes = deductResources(st, cost)
            val statusMap = st.boatStatus.toMutableMap().apply {
                put(boatId, TransportState(b.maxHull, 100, true))
            }
            val next = advanceMission(
                st.copy(
                    resources = nextRes,
                    unlockedBoats = (st.unlockedBoats + boatId).distinct(),
                    boatStatus = statusMap,
                    activeBoatId = boatId
                ),
                "CRAFT", 1
            )
            simulation.loadIsland(next.islandId, next)
            postNotice(if (owned) "Repaired & Refueled ${b.name}!" else "Built ${b.name}! Ready at Coastal Dock.")
            next
        }
    }

    fun buildOrUpgradeStructure(buildingId: String) {
        val b = WorldCatalog.buildingById(buildingId) ?: return
        _gameState.update { st ->
            val curLv = st.buildings[buildingId] ?: 0
            if (curLv >= b.maxLevel) {
                postNotice("${b.name} is already Max Level")
                return@update st
            }
            val scaledCost = b.baseCost.mapValues { (_, amt) -> amt * (curLv + 1) }
            if (!hasResources(st, scaledCost)) {
                postNotice("Need ${formatCost(scaledCost)} for ${b.name}")
                return@update st
            }
            val nextRes = deductResources(st, scaledCost)
            val nextBuildings = st.buildings.toMutableMap().apply { put(buildingId, curLv + 1) }
            val newMaxHp = 100f + ((nextBuildings["shelter"] ?: 1) - 1) * 15f
            val next = advanceMission(
                st.copy(resources = nextRes, buildings = nextBuildings, maxHealth = newMaxHp, health = min(newMaxHp, st.health + 20f)),
                "BUILD", 1
            )
            simulation.syncBuildings(next)
            postNotice("${b.name} upgraded to Lv.${curLv + 1}!")
            next
        }
    }

    fun harvestBaseFarm() {
        _gameState.update { st ->
            val farmLv = st.buildings["farm"] ?: 0
            if (farmLv <= 0) {
                postNotice("Build the Hydroponic Farm & Garden first!")
                return@update st
            }
            var next = addResourceToState(st, "berries", 3 * farmLv)
            next = addResourceToState(next, "herbs", 2 * farmLv)
            next = addResourceToState(next, "water", 2 * farmLv)
            postNotice("Harvested Farm: +${3 * farmLv} Berries, +${2 * farmLv} Herbs, +${2 * farmLv} Water!")
            next
        }
    }

    fun selectActiveMission(missionId: String) {
        _gameState.update { it.copy(activeMissionId = missionId, activeMissionProgress = 0) }
        postNotice("Tracked Mission: ${MissionCatalog.missionById(missionId).title}")
    }

    // Cloud Save & Load
    fun saveCurrentToCloud(slotName: String? = null, silent: Boolean = false) {
        if (isSavingCloud) return
        val current = _gameState.value.let { if (slotName != null) it.copy(slotName = slotName) else it }
        viewModelScope.launch {
            isSavingCloud = true
            try {
                if (!silent) _saveStatus.value = "Saving..."
                val res = saveRepository.saveGame(currentUserId, current.slotId, current)
                if (res.isSuccess) {
                    _saveStatus.value = "Saved to Cloud"
                    if (!silent) postNotice("Progress saved to cloud (${current.slotName})")
                } else {
                    _saveStatus.value = "Save Error"
                    if (!silent) postNotice("Cloud save failed: ${res.exceptionOrNull()?.localizedMessage}")
                }
            } finally {
                isSavingCloud = false
            }
        }
    }

    fun createNewSaveSlot(slotName: String) {
        val id = "slot_${System.currentTimeMillis()}"
        _gameState.update { it.copy(slotId = id, slotName = slotName.ifBlank { "Expedition Save" }) }
        saveCurrentToCloud(slotName)
    }

    fun loadSaveSlot(slot: SaveSlot) {
        val loaded = slot.toGameState()
        _gameState.value = loaded
        simulation.loadIsland(loaded.islandId, loaded)
        closeModal()
        postNotice("Loaded cloud save: ${loaded.slotName}")
    }

    fun deleteSaveSlot(slotId: String) {
        viewModelScope.launch {
            saveRepository.deleteSaveSlot(currentUserId, slotId)
        }
    }

    // Multiplayer-Ready Co-op Expedition Lobbies
    fun createCoopExpedition(missionTitle: String) {
        viewModelScope.launch {
            val res = expeditionRepository.createLobby(
                hostName = playerDisplayName,
                islandId = _gameState.value.islandId,
                missionTitle = missionTitle.ifBlank { MissionCatalog.missionById(_gameState.value.activeMissionId).title }
            )
            if (res.isSuccess) postNotice("Co-op Squad Lobby created!")
            else postNotice("Lobby failed: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    fun joinCoopExpedition(lobby: ExpeditionLobby) {
        viewModelScope.launch {
            val res = expeditionRepository.joinLobbyById(lobby, playerDisplayName)
            if (res.isSuccess) postNotice("Joined ${lobby.hostName}'s squad (${lobby.roomCode})!")
            else postNotice("Could not join lobby: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    fun toggleCoopReady(lobby: ExpeditionLobby) {
        viewModelScope.launch {
            expeditionRepository.toggleReady(lobby)
        }
    }

    fun launchCoopExpedition(lobby: ExpeditionLobby) {
        viewModelScope.launch {
            val res = expeditionRepository.updateLobbyStatus(lobby, "active")
            if (res.isSuccess) {
                val targetIsland = lobby.islandId
                _gameState.update { st ->
                    val unlocked = (st.unlockedIslands + targetIsland).distinct()
                    st.copy(islandId = targetIsland, unlockedIslands = unlocked)
                }
                simulation.loadIsland(targetIsland, _gameState.value)
                closeModal()
                postNotice("Co-op Expedition launched on ${WorldCatalog.islandById(targetIsland).name}!")
            }
        }
    }

    fun deleteCoopExpedition(lobbyId: String) {
        viewModelScope.launch {
            expeditionRepository.deleteLobby(lobbyId)
        }
    }

    private fun hasResources(st: GameState, cost: Map<String, Int>): Boolean =
        cost.all { (k, amt) -> (st.resources[k] ?: 0) >= amt }

    private fun deductResources(st: GameState, cost: Map<String, Int>): Map<String, Int> {
        val m = st.resources.toMutableMap()
        cost.forEach { (k, amt) -> m[k] = ((m[k] ?: 0) - amt).coerceAtLeast(0) }
        return m
    }

    private fun formatCost(cost: Map<String, Int>): String =
        cost.entries.joinToString(", ") { "${it.value} ${it.key}" }

    private fun addResourceToState(st: GameState, key: String, amount: Int): GameState {
        val storageBonus = 1f + (st.buildings["storage"] ?: 0) * 0.15f
        val pathfinderBonus = if (st.activeCompanionIds.contains("elena_vance")) 0.25f else 0f
        val totalAmt = max(1, (amount * (storageBonus + pathfinderBonus)).toInt())
        val map = st.resources.toMutableMap().apply {
            put(key, (get(key) ?: 0) + totalAmt)
        }
        return st.copy(resources = map)
    }

    private fun addXpAndCoins(st: GameState, xpGain: Int, coinGain: Int): GameState {
        var newXp = st.xp + xpGain
        var newLv = st.level
        while (newXp >= newLv * 120) {
            newXp -= newLv * 120
            newLv++
        }
        return st.copy(xp = newXp, level = newLv, coins = st.coins + coinGain)
    }

    private fun advanceMission(st: GameState, action: String, delta: Int): GameState {
        val active = MissionCatalog.missionById(st.activeMissionId)
        if (active.targetAction != action) return st
        val nextProg = st.activeMissionProgress + delta
        if (nextProg < active.targetCount) {
            return st.copy(activeMissionProgress = nextProg)
        }
        val completed = (st.completedMissions + active.id).distinct()
        val nextMission = MissionCatalog.allMissions.firstOrNull { !completed.contains(it.id) }?.id ?: active.id
        postNotice("Mission Complete: ${active.title}! (+${active.rewardCoins} Credits, +${active.rewardXp} XP)")
        return addXpAndCoins(
            st.copy(
                completedMissions = completed,
                activeMissionId = nextMission,
                activeMissionProgress = 0
            ),
            active.rewardXp,
            active.rewardCoins
        )
    }

    private companion object {
        const val TAG = "GameViewModel"
    }
}
