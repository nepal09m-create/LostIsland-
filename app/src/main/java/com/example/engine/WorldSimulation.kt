package com.example.engine

import com.example.model.BiomeType
import com.example.model.GameState
import com.example.model.WorldCatalog
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class TravelMode {
    ON_FOOT,
    VEHICLE,
    AIRCRAFT,
    BOAT,
    DIVING
}

enum class EntityKind {
    TREE,
    ROCK,
    CRATE,
    BERRY_BUSH,
    CAMPFIRE,
    BUNKER,
    SHIPWRECK,
    PEARL_DIVE,
    FISHING_SPOT,
    DOCK,
    NPC_SURVIVOR,
    WILD_PET,
    ENEMY,
    PARKED_VEHICLE,
    DOCKED_BOAT,
    BUILDING
}

data class WorldEntity(
    val id: String,
    val kind: EntityKind,
    val label: String,
    val subId: String = "",
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var active: Boolean = true,
    var hitFlash: Float = 0f,
    var aiTimer: Float = 0f,
    val colorR: Float = 0.6f,
    val colorG: Float = 0.6f,
    val colorB: Float = 0.6f
)

data class Projectile3D(
    var x: Float,
    var y: Float,
    var z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    var life: Float,
    val damage: Float,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    val fromPlayer: Boolean = true
)

data class CompanionAgent(
    val id: String,
    val name: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var animPhase: Float,
    var attackCooldown: Float,
    val r: Float,
    val g: Float,
    val b: Float
)

data class PetAgent(
    val id: String,
    val name: String,
    val modelType: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var animPhase: Float,
    var alertText: String = "",
    val r: Float,
    val g: Float,
    val b: Float
)

data class InteractionPrompt(
    val entityId: String,
    val kind: EntityKind,
    val label: String,
    val subId: String
)

data class WorldEvent(
    val type: String, // "GATHER", "HUNT", "DAMAGE_PLAYER", "LOOT", "PET_ALERT", "MISSION_STEP"
    val resourceKey: String = "",
    val amount: Int = 0,
    val floatVal: Float = 0f,
    val message: String = ""
)

class WorldSimulation {
    val lock = Any()

    @Volatile var currentIslandId: String = "emerald_jungle"
        private set

    @Volatile var playerX: Float = 0f
    @Volatile var playerY: Float = 1.5f
    @Volatile var playerZ: Float = 18f
    @Volatile var playerYaw: Float = 0f
    @Volatile var playerSpeed: Float = 0f
    var animPhase: Float = 0f
    var attackAnim: Float = 0f
    var muzzleFlash: Float = 0f
    var playerHitFlash: Float = 0f

    @Volatile var camYaw: Float = 0f
    @Volatile var camPitch: Float = 24f
    var camDistance: Float = 11.5f

    @Volatile var travelMode: TravelMode = TravelMode.ON_FOOT
    @Volatile var simTimeSec: Float = 0f
    @Volatile var stormStrength: Float = 0f
    @Volatile var dayProgress: Float = 8.5f

    // Input vector from virtual thumbstick (-1..1)
    @Volatile var inputMoveX: Float = 0f
    @Volatile var inputMoveY: Float = 0f
    @Volatile var sprinting: Boolean = false

    val entities = mutableListOf<WorldEntity>()
    val projectiles = mutableListOf<Projectile3D>()
    val companions = mutableListOf<CompanionAgent>()
    var activePet: PetAgent? = null

    @Volatile var nearestPrompt: InteractionPrompt? = null
        private set

    private var attackCooldown = 0f
    private var petScoutCooldown = 0f
    private var wavePhase = 0f

    fun loadIsland(islandId: String, state: GameState) {
        synchronized(lock) {
            currentIslandId = islandId
            entities.clear()
            projectiles.clear()
            companions.clear()
            activePet = null

            val island = WorldCatalog.islandById(islandId)
            val rng = Random(islandId.hashCode() + 42)

            // Spawn player near safe beach/camp clearing
            playerX = 0f
            playerZ = 20f
            playerY = max(0f, terrainHeight(islandId, playerX, playerZ))
            playerYaw = 180f
            camYaw = 180f
            travelMode = TravelMode.ON_FOOT

            // Campfire at base camp center
            addEntity(EntityKind.CAMPFIRE, "Campfire & Rest", "camp", 0f, 12f, hp = 999f, r = 1.0f, g = 0.55f, b = 0.15f)

            // Dock & Active Boat at southern shoreline
            addEntity(EntityKind.DOCK, "Coastal Boat Dock", "dock", -10f, 35f, hp = 999f, r = 0.55f, g = 0.38f, b = 0.22f)
            val boat = WorldCatalog.boatById(state.activeBoatId)
            addEntity(
                EntityKind.DOCKED_BOAT,
                "Sail ${boat.name}",
                boat.id,
                -10f,
                40f,
                hp = 999f,
                r = boat.hullRgb.first,
                g = boat.hullRgb.second,
                b = boat.hullRgb.third
            )

            // Fishing spot off the pier
            addEntity(EntityKind.FISHING_SPOT, "Cast Fishing Line", "fish", -17f, 37f, hp = 999f, r = 0.25f, g = 0.85f, b = 0.95f)

            // Shipwreck & Underwater Pearl Dive spot
            addEntity(EntityKind.SHIPWRECK, "Explore Shipwreck", "wreck", 26f, 38f, hp = 999f, r = 0.45f, g = 0.32f, b = 0.22f)
            addEntity(EntityKind.PEARL_DIVE, "Dive Underwater Vault", "dive", 32f, 43f, hp = 999f, r = 0.2f, g = 0.95f, b = 0.85f)

            // Secret Underground Bunker / Ancient Ruins on island interior
            val bunkerLabel = when (island.biome) {
                BiomeType.ANCIENT_TREASURE -> "Enter Crown Temple Vault"
                BiomeType.MILITARY_RESEARCH -> "Breach Sector-9 Bunker"
                BiomeType.ABANDONED_ATOLL -> "Enter Underground Bunker"
                else -> "Explore Hidden Hatch"
            }
            addEntity(EntityKind.BUNKER, bunkerLabel, islandId, 16f, -18f, hp = 999f, r = 0.48f, g = 0.52f, b = 0.55f)

            // Native Companion NPC at camp / island landmark
            island.nativeCompanionId?.let { compId ->
                WorldCatalog.companionById(compId)?.let { comp ->
                    addEntity(
                        EntityKind.NPC_SURVIVOR,
                        "Talk to ${comp.name}",
                        comp.id,
                        4.5f,
                        10.5f,
                        hp = 999f,
                        r = comp.coatRgb.first,
                        g = comp.coatRgb.second,
                        b = comp.coatRgb.third
                    )
                }
            }

            // Native Wild Pet if not yet tamed
            island.nativePetId?.let { petId ->
                val alreadyTamed = state.pets[petId]?.tamed == true
                if (!alreadyTamed) {
                    WorldCatalog.petById(petId)?.let { pet ->
                        addEntity(
                            EntityKind.WILD_PET,
                            "Tame ${pet.defaultName} (${pet.species})",
                            pet.id,
                            -12f,
                            14f,
                            hp = 999f,
                            r = pet.furRgb.first,
                            g = pet.furRgb.second,
                            b = pet.furRgb.third
                        )
                    }
                }
            }

            // Parked Land/Air Vehicle if unlocked or salvageable wreck
            val activeVehId = state.activeVehicleId.ifBlank {
                state.unlockedVehicles.firstOrNull() ?: "offroad_jeep"
            }
            val veh = WorldCatalog.vehicleById(activeVehId)
            if (veh != null && state.unlockedVehicles.contains(veh.id)) {
                addEntity(
                    EntityKind.PARKED_VEHICLE,
                    "Board ${veh.name}",
                    veh.id,
                    8f,
                    19f,
                    hp = 999f,
                    r = veh.bodyRgb.first,
                    g = veh.bodyRgb.second,
                    b = veh.bodyRgb.third
                )
            }

            // Placed Base Buildings around Haven Cove or Home Camp
            syncBuildings(state)

            // Trees, Rocks, Crates, Berry Bushes across the island
            repeat(24) { i ->
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val dist = 10f + rng.nextFloat() * 28f
                val tx = cos(angle) * dist
                val tz = sin(angle) * dist - 4f
                if (terrainHeight(islandId, tx, tz) > 0.6f && hypot(tx, tz - 14f) > 5.5f) {
                    val isTree = i % 3 != 0
                    if (isTree) {
                        val tr = when (island.biome) {
                            BiomeType.SNOW_MOUNTAIN -> Triple(0.20f, 0.42f, 0.34f)
                            BiomeType.DESERT_DUNES -> Triple(0.55f, 0.58f, 0.25f)
                            BiomeType.VOLCANIC_CALDERA -> Triple(0.28f, 0.22f, 0.20f)
                            else -> Triple(0.16f, 0.56f, 0.24f)
                        }
                        addEntity(EntityKind.TREE, "Harvest Timber", "wood", tx, tz, hp = 40f, r = tr.first, g = tr.second, b = tr.third)
                    } else {
                        addEntity(EntityKind.ROCK, "Mine Stone & Ore", "ore", tx, tz, hp = 55f, r = 0.52f, g = 0.54f, b = 0.58f)
                    }
                }
            }

            repeat(7) {
                val tx = (rng.nextFloat() - 0.5f) * 44f
                val tz = (rng.nextFloat() - 0.5f) * 40f - 4f
                if (terrainHeight(islandId, tx, tz) > 0.5f) {
                    addEntity(EntityKind.BERRY_BUSH, "Forage Berries & Herbs", "berries", tx, tz, hp = 20f, r = 0.22f, g = 0.68f, b = 0.30f)
                }
            }

            repeat(5) {
                val tx = (rng.nextFloat() - 0.5f) * 48f
                val tz = (rng.nextFloat() - 0.5f) * 44f - 6f
                if (terrainHeight(islandId, tx, tz) > 0.4f) {
                    addEntity(EntityKind.CRATE, "Scavenge Supply Crate", "scrap", tx, tz, hp = 25f, r = 0.78f, g = 0.56f, b = 0.24f)
                }
            }

            // Hostile Wildlife / Raiders (none on peaceful Haven Cove unless mission)
            val enemyCount = if (island.hazardLevel == 0) 0 else 4 + island.hazardLevel * 2
            repeat(enemyCount) { idx ->
                val ex = (rng.nextFloat() - 0.5f) * 46f
                val ez = -26f + rng.nextFloat() * 34f
                if (terrainHeight(islandId, ex, ez) > 0.6f) {
                    val label = when (island.biome) {
                        BiomeType.SNOW_MOUNTAIN -> if (idx % 2 == 0) "Frost Bear" else "Ice Raider"
                        BiomeType.VOLCANIC_CALDERA -> if (idx % 2 == 0) "Magma Stalker" else "Thermal Drone"
                        BiomeType.MILITARY_RESEARCH -> if (idx % 2 == 0) "Security Drone" else "Rogue Mercenary"
                        BiomeType.DANGEROUS_WILDS -> if (idx % 2 == 0) "Alpha Panther" else "Razor Boar"
                        else -> if (idx % 2 == 0) "Wild Boar" else "Island Raider"
                    }
                    val er = if (island.biome == BiomeType.VOLCANIC_CALDERA) 0.92f else 0.76f
                    val eg = if (island.biome == BiomeType.MILITARY_RESEARCH) 0.24f else 0.28f
                    val eb = if (island.biome == BiomeType.MILITARY_RESEARCH) 0.36f else 0.22f
                    addEntity(
                        EntityKind.ENEMY,
                        label,
                        "enemy_$idx",
                        ex,
                        ez,
                        hp = 50f + island.hazardLevel * 22f,
                        r = er,
                        g = eg,
                        b = eb
                    )
                }
            }

            syncSquadAndPet(state)
        }
    }

    fun syncBuildings(state: GameState) {
        synchronized(lock) {
            entities.removeAll { it.kind == EntityKind.BUILDING }
            val spots = listOf(
                "shelter" to Pair(-5f, 8f),
                "houses" to Pair(-12f, 5f),
                "farm" to Pair(7f, 6f),
                "workshop" to Pair(-7f, 15f),
                "storage" to Pair(10f, 14f),
                "watchtower" to Pair(14f, 4f)
            )
            spots.forEach { (bId, pos) ->
                val lv = state.buildings[bId] ?: 0
                if (lv > 0) {
                    val def = WorldCatalog.buildingById(bId)
                    addEntity(
                        EntityKind.BUILDING,
                        "${def?.name ?: bId} Lv.$lv",
                        bId,
                        pos.first,
                        pos.second,
                        hp = 999f,
                        r = 0.62f,
                        g = 0.48f,
                        b = 0.32f
                    )
                }
            }
        }
    }

    fun syncSquadAndPet(state: GameState) {
        synchronized(lock) {
            companions.clear()
            state.activeCompanionIds.forEachIndexed { idx, cid ->
                WorldCatalog.companionById(cid)?.let { def ->
                    companions.add(
                        CompanionAgent(
                            id = def.id,
                            name = def.name,
                            x = playerX - 2.5f + idx * 2.2f,
                            y = playerY,
                            z = playerZ + 2.2f,
                            yaw = playerYaw,
                            animPhase = idx * 1.1f,
                            attackCooldown = 0f,
                            r = def.coatRgb.first,
                            g = def.coatRgb.second,
                            b = def.coatRgb.third
                        )
                    )
                }
            }

            val petId = state.activePetId
            val petState = state.pets[petId]
            activePet = if (petId.isNotBlank() && petState?.tamed == true) {
                WorldCatalog.petById(petId)?.let { def ->
                    PetAgent(
                        id = def.id,
                        name = petState.customName.ifBlank { def.defaultName },
                        modelType = def.modelType,
                        x = playerX + 1.8f,
                        y = playerY,
                        z = playerZ + 1.4f,
                        yaw = playerYaw,
                        animPhase = 0f,
                        r = def.furRgb.first,
                        g = def.furRgb.second,
                        b = def.furRgb.third
                    )
                }
            } else null
        }
    }

    private fun addEntity(
        kind: EntityKind,
        label: String,
        subId: String,
        x: Float,
        z: Float,
        hp: Float,
        r: Float,
        g: Float,
        b: Float
    ) {
        val h = terrainHeight(currentIslandId, x, z)
        val y = when (kind) {
            EntityKind.DOCKED_BOAT, EntityKind.FISHING_SPOT -> 0.05f
            EntityKind.PEARL_DIVE -> -0.6f
            EntityKind.SHIPWRECK -> max(-0.4f, h)
            else -> max(0.0f, h)
        }
        entities.add(
            WorldEntity(
                id = "${kind.name}_${entities.size}_${subId}",
                kind = kind,
                label = label,
                subId = subId,
                x = x,
                y = y,
                z = z,
                hp = hp,
                maxHp = hp,
                colorR = r,
                colorG = g,
                colorB = b
            )
        )
    }

    fun step(dt: Float, state: GameState): List<WorldEvent> {
        val events = mutableListOf<WorldEvent>()
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            simTimeSec += clampedDt
            wavePhase += clampedDt * (1.8f + state.weather.stormIntensity * 2.4f)
            stormStrength = state.weather.stormIntensity
            dayProgress = state.timeOfDay

            if (attackCooldown > 0f) attackCooldown -= clampedDt
            if (attackAnim > 0f) attackAnim = max(0f, attackAnim - clampedDt * 4f)
            if (muzzleFlash > 0f) muzzleFlash = max(0f, muzzleFlash - clampedDt * 8f)
            if (playerHitFlash > 0f) playerHitFlash = max(0f, playerHitFlash - clampedDt * 3f)
            if (petScoutCooldown > 0f) petScoutCooldown -= clampedDt

            // Move player relative to camera yaw
            val ix = inputMoveX
            val iy = inputMoveY
            val mag = hypot(ix, iy)
            if (mag > 0.08f) {
                val baseSpeed = when (travelMode) {
                    TravelMode.ON_FOOT -> if (sprinting && state.stamina > 5f) 9.4f else 6.0f
                    TravelMode.VEHICLE -> (WorldCatalog.vehicleById(state.activeVehicleId)?.maxSpeed ?: 13f)
                    TravelMode.AIRCRAFT -> (WorldCatalog.vehicleById(state.activeVehicleId)?.maxSpeed ?: 19f)
                    TravelMode.BOAT -> (WorldCatalog.boatById(state.activeBoatId).speedKnots)
                    TravelMode.DIVING -> 4.6f
                }
                val yawRad = Math.toRadians(camYaw.toDouble()).toFloat()
                // Forward direction is -sin(yaw), -cos(yaw)
                val fwdX = -sin(yawRad)
                val fwdZ = -cos(yawRad)
                val rightX = cos(yawRad)
                val rightZ = -sin(yawRad)

                val moveDirX = (fwdX * iy + rightX * ix) / max(1f, mag)
                val moveDirZ = (fwdZ * iy + rightZ * ix) / max(1f, mag)

                val nextX = (playerX + moveDirX * baseSpeed * min(1f, mag) * clampedDt).coerceIn(-68f, 68f)
                val nextZ = (playerZ + moveDirZ * baseSpeed * min(1f, mag) * clampedDt).coerceIn(-68f, 68f)
                val groundH = terrainHeight(currentIslandId, nextX, nextZ)

                when (travelMode) {
                    TravelMode.BOAT -> {
                        // Boats sail in water or shallow shoreline
                        if (groundH < 0.7f) {
                            playerX = nextX
                            playerZ = nextZ
                        }
                        playerY = waveHeightAt(playerX, playerZ) + 0.15f
                    }
                    TravelMode.AIRCRAFT -> {
                        playerX = nextX
                        playerZ = nextZ
                        val targetAlt = max(groundH + 7.5f, 8.5f)
                        playerY += (targetAlt - playerY) * min(1f, clampedDt * 3f)
                    }
                    TravelMode.DIVING -> {
                        playerX = nextX
                        playerZ = nextZ
                        playerY = min(-0.8f, max(groundH + 0.4f, -2.8f))
                    }
                    else -> {
                        playerX = nextX
                        playerZ = nextZ
                        playerY = max(0f, groundH)
                    }
                }

                val targetYaw = Math.toDegrees(atan2(-moveDirX.toDouble(), -moveDirZ.toDouble())).toFloat()
                playerYaw = lerpAngle(playerYaw, targetYaw, clampedDt * 10f)
                playerSpeed = baseSpeed * min(1f, mag)
                animPhase += clampedDt * (if (sprinting) 12f else 8f)
            } else {
                playerSpeed = 0f
                if (travelMode == TravelMode.BOAT) {
                    playerY = waveHeightAt(playerX, playerZ) + 0.15f
                } else if (travelMode == TravelMode.AIRCRAFT) {
                    val groundH = terrainHeight(currentIslandId, playerX, playerZ)
                    val targetAlt = max(groundH + 7.0f, 8.0f)
                    playerY += (targetAlt - playerY) * min(1f, clampedDt * 2f)
                }
            }

            // Update Companions AI (follow player, fight nearby enemies)
            companions.forEachIndexed { idx, comp ->
                val targetEnemy = entities.firstOrNull {
                    it.active && it.kind == EntityKind.ENEMY && hypot(it.x - comp.x, it.z - comp.z) < 15f
                }
                val (tx, tz) = if (targetEnemy != null) {
                    Pair(targetEnemy.x, targetEnemy.z)
                } else {
                    val angle = Math.toRadians((playerYaw + 140f + idx * 55f).toDouble()).toFloat()
                    Pair(playerX + sin(angle) * 3.4f, playerZ + cos(angle) * 3.4f)
                }
                val dx = tx - comp.x
                val dz = tz - comp.z
                val dist = hypot(dx, dz)
                if (dist > 2.2f) {
                    comp.x += (dx / dist) * 5.2f * clampedDt
                    comp.z += (dz / dist) * 5.2f * clampedDt
                    comp.y = max(0f, terrainHeight(currentIslandId, comp.x, comp.z))
                    comp.yaw = Math.toDegrees(atan2(-dx.toDouble(), -dz.toDouble())).toFloat()
                    comp.animPhase += clampedDt * 8f
                }
                if (comp.attackCooldown > 0f) comp.attackCooldown -= clampedDt
                if (targetEnemy != null && dist < 11f && comp.attackCooldown <= 0f) {
                    comp.attackCooldown = 1.4f
                    val dmg = 16f
                    val pDist = max(0.5f, hypot(targetEnemy.x - comp.x, targetEnemy.z - comp.z))
                    projectiles.add(
                        Projectile3D(
                            x = comp.x, y = comp.y + 1.2f, z = comp.z,
                            vx = ((targetEnemy.x - comp.x) / pDist) * 24f,
                            vy = 0f,
                            vz = ((targetEnemy.z - comp.z) / pDist) * 24f,
                            life = 0.8f,
                            damage = dmg,
                            colorR = 0.35f, colorG = 0.95f, colorB = 0.65f,
                            fromPlayer = true
                        )
                    )
                }
            }

            // Update Pet AI
            activePet?.let { pet ->
                val petState = state.pets[pet.id]
                val cmd = petState?.command ?: com.example.model.PetCommand.FOLLOW
                val nearestEnemy = entities.firstOrNull {
                    it.active && it.kind == EntityKind.ENEMY && hypot(it.x - playerX, it.z - playerZ) < 16f
                }
                val targetPos = when {
                    cmd == com.example.model.PetCommand.STAY -> Pair(0f, 13f)
                    cmd == com.example.model.PetCommand.ATTACK && nearestEnemy != null -> Pair(nearestEnemy.x, nearestEnemy.z)
                    else -> {
                        val sideAngle = Math.toRadians((playerYaw + 115f).toDouble()).toFloat()
                        Pair(playerX + sin(sideAngle) * 2.3f, playerZ + cos(sideAngle) * 2.3f)
                    }
                }
                val dx = targetPos.first - pet.x
                val dz = targetPos.second - pet.z
                val d = hypot(dx, dz)
                if (d > 1.2f) {
                    pet.x += (dx / d) * 6.8f * clampedDt
                    pet.z += (dz / d) * 6.8f * clampedDt
                    pet.y = max(0f, terrainHeight(currentIslandId, pet.x, pet.z)) + (if (pet.modelType == "BIRD") 2.2f else 0f)
                    pet.yaw = Math.toDegrees(atan2(-dx.toDouble(), -dz.toDouble())).toFloat()
                    pet.animPhase += clampedDt * 12f
                } else if (pet.modelType == "BIRD") {
                    pet.y = max(0f, terrainHeight(currentIslandId, pet.x, pet.z)) + 2.2f + sin(simTimeSec * 4f) * 0.25f
                }

                if (cmd == com.example.model.PetCommand.ATTACK && nearestEnemy != null && d < 2.2f && petScoutCooldown <= 0f) {
                    petScoutCooldown = 1.6f
                    nearestEnemy.hp -= (10f + (petState?.level ?: 1) * 4f)
                    nearestEnemy.hitFlash = 1f
                    if (nearestEnemy.hp <= 0f) {
                        nearestEnemy.active = false
                        events.add(WorldEvent("HUNT", "meat", 2, message = "${pet.name} defeated ${nearestEnemy.label}!"))
                    }
                } else if (cmd == com.example.model.PetCommand.SCOUT && petScoutCooldown <= 0f) {
                    petScoutCooldown = 9f
                    if (nearestEnemy != null) {
                        events.add(WorldEvent("PET_ALERT", message = "${pet.name} senses ${nearestEnemy.label} nearby!"))
                    } else {
                        val crate = entities.firstOrNull { it.active && (it.kind == EntityKind.CRATE || it.kind == EntityKind.BUNKER) }
                        if (crate != null) {
                            events.add(WorldEvent("PET_ALERT", message = "${pet.name} spotted ${crate.label} (${hypot(crate.x - playerX, crate.z - playerZ).toInt()}m away)"))
                        }
                    }
                }
            }

            // Update Enemies AI
            entities.forEach { ent ->
                if (!ent.active) return@forEach
                if (ent.hitFlash > 0f) ent.hitFlash = max(0f, ent.hitFlash - clampedDt * 4f)
                if (ent.kind == EntityKind.ENEMY) {
                    val dx = playerX - ent.x
                    val dz = playerZ - ent.z
                    val dist = hypot(dx, dz)
                    ent.aiTimer -= clampedDt
                    if (dist < 18f && travelMode != TravelMode.AIRCRAFT && travelMode != TravelMode.BOAT) {
                        if (dist > 2.4f) {
                            ent.x += (dx / dist) * 3.1f * clampedDt
                            ent.z += (dz / dist) * 3.1f * clampedDt
                            ent.y = max(0f, terrainHeight(currentIslandId, ent.x, ent.z))
                            ent.yaw = Math.toDegrees(atan2(-dx.toDouble(), -dz.toDouble())).toFloat()
                        } else if (ent.aiTimer <= 0f) {
                            ent.aiTimer = 1.6f
                            val rawDmg = 6f + WorldCatalog.islandById(currentIslandId).hazardLevel * 2.5f
                            val armorReduction = 1f - (state.armorTier * 0.14f).coerceAtMost(0.55f)
                            playerHitFlash = 1f
                            events.add(WorldEvent("DAMAGE_PLAYER", floatVal = rawDmg * armorReduction, message = "Hit by ${ent.label}!"))
                        }
                    }
                }
            }

            // Update Projectiles
            val projIter = projectiles.iterator()
            while (projIter.hasNext()) {
                val p = projIter.next()
                p.x += p.vx * clampedDt
                p.y += p.vy * clampedDt
                p.z += p.vz * clampedDt
                p.life -= clampedDt
                var hit = false
                if (p.fromPlayer) {
                    for (ent in entities) {
                        if (!ent.active) continue
                        if (ent.kind == EntityKind.ENEMY && hypot(ent.x - p.x, ent.z - p.z) < 1.8f) {
                            ent.hp -= p.damage
                            ent.hitFlash = 1f
                            hit = true
                            if (ent.hp <= 0f) {
                                ent.active = false
                                events.add(WorldEvent("HUNT", "meat", 2, message = "Eliminated ${ent.label} (+XP, +2 Meat)"))
                            }
                            break
                        }
                    }
                }
                if (hit || p.life <= 0f) {
                    projIter.remove()
                }
            }

            // Find nearest interactable entity within 4.8m
            var best: WorldEntity? = null
            var bestDist = 4.8f
            for (ent in entities) {
                if (!ent.active || ent.kind == EntityKind.ENEMY || ent.kind == EntityKind.BUILDING) continue
                val d = hypot(ent.x - playerX, ent.z - playerZ)
                if (d < bestDist) {
                    bestDist = d
                    best = ent
                }
            }
            nearestPrompt = best?.let { InteractionPrompt(it.id, it.kind, it.label, it.subId) }
        }
        return events
    }

    fun triggerPlayerAttack(state: GameState): List<WorldEvent> {
        val events = mutableListOf<WorldEvent>()
        synchronized(lock) {
            if (attackCooldown > 0f) return events
            val weapon = WorldCatalog.weaponById(state.equippedWeaponId)
            val weaponLv = state.weaponLevels[weapon.id] ?: 1
            val compBonus = if (state.activeCompanionIds.contains("marcus_thorne")) 1.3f else 1f
            val damage = weapon.baseDamage * (1f + (weaponLv - 1) * 0.22f) * compBonus
            attackCooldown = weapon.fireRateSec
            attackAnim = 1f
            if (weapon.range > 5f) muzzleFlash = 1f

            // Find target enemy or resource node in front / within range
            val rad = Math.toRadians(playerYaw.toDouble()).toFloat()
            val dirX = -sin(rad)
            val dirZ = -cos(rad)

            val targetEnemy = entities
                .filter { it.active && it.kind == EntityKind.ENEMY }
                .minByOrNull { hypot(it.x - playerX, it.z - playerZ) }
                ?.takeIf { hypot(it.x - playerX, it.z - playerZ) <= weapon.range }

            if (weapon.range > 5f) {
                val tx: Float
                val tz: Float
                if (targetEnemy != null) {
                    val d = max(0.5f, hypot(targetEnemy.x - playerX, targetEnemy.z - playerZ))
                    tx = (targetEnemy.x - playerX) / d
                    tz = (targetEnemy.z - playerZ) / d
                } else {
                    tx = dirX
                    tz = dirZ
                }
                val isPlasma = weapon.id == "pulse_rifle"
                projectiles.add(
                    Projectile3D(
                        x = playerX + tx * 0.8f,
                        y = playerY + 1.3f,
                        z = playerZ + tz * 0.8f,
                        vx = tx * 34f,
                        vy = 0f,
                        vz = tz * 34f,
                        life = weapon.range / 34f,
                        damage = damage,
                        colorR = if (isPlasma) 0.2f else 1.0f,
                        colorG = if (isPlasma) 0.9f else 0.78f,
                        colorB = if (isPlasma) 1.0f else 0.28f,
                        fromPlayer = true
                    )
                )
            } else {
                // Melee strike hits enemy or resource node in melee reach
                if (targetEnemy != null) {
                    targetEnemy.hp -= damage
                    targetEnemy.hitFlash = 1f
                    if (targetEnemy.hp <= 0f) {
                        targetEnemy.active = false
                        events.add(WorldEvent("HUNT", "meat", 2, message = "Defeated ${targetEnemy.label}!"))
                    }
                } else {
                    val node = entities.firstOrNull {
                        it.active && (it.kind == EntityKind.TREE || it.kind == EntityKind.ROCK || it.kind == EntityKind.CRATE || it.kind == EntityKind.BERRY_BUSH) &&
                            hypot(it.x - playerX, it.z - playerZ) <= 4.0f
                    }
                    if (node != null) {
                        node.hp -= damage
                        node.hitFlash = 1f
                        if (node.hp <= 0f) {
                            node.active = false
                            val (res, amt) = harvestYield(node.kind)
                            events.add(WorldEvent("GATHER", res, amt, message = "Gathered +$amt ${res.replaceFirstChar { it.uppercase() }}"))
                        }
                    }
                }
            }
        }
        return events
    }

    fun consumeEntity(entityId: String): Pair<String, Int>? {
        synchronized(lock) {
            val ent = entities.firstOrNull { it.id == entityId && it.active } ?: return null
            ent.active = false
            return harvestYield(ent.kind)
        }
    }

    private fun harvestYield(kind: EntityKind): Pair<String, Int> = when (kind) {
        EntityKind.TREE -> "wood" to 4
        EntityKind.ROCK -> if (Random.nextFloat() < 0.45f) "ore" to 3 else "stone" to 4
        EntityKind.CRATE -> if (Random.nextFloat() < 0.4f) "fuel" to 2 else "scrap" to 4
        EntityKind.BERRY_BUSH -> if (Random.nextFloat() < 0.4f) "herbs" to 3 else "berries" to 4
        EntityKind.PEARL_DIVE -> "relics" to 2
        EntityKind.SHIPWRECK -> "scrap" to 6
        else -> "wood" to 2
    }

    fun waveHeightAt(x: Float, z: Float): Float {
        val amp = 0.14f + stormStrength * 0.48f
        return sin(x * 0.25f + wavePhase) * amp + cos(z * 0.22f + wavePhase * 0.85f) * amp * 0.8f
    }

    fun terrainHeight(islandId: String, x: Float, z: Float): Float {
        val dist = hypot(x, z)
        // Island radius ~34m, smoothly drops below sea level (y=0) into ocean
        val islandMask = ((36f - dist) / 14f).coerceIn(-1.5f, 1.4f)
        if (islandMask <= -0.8f) return -3.2f

        val base = when (islandId) {
            "frostpeak_ridge" -> {
                val peak = max(0f, (20f - dist) * 0.36f)
                peak + sin(x * 0.14f) * cos(z * 0.14f) * 1.4f
            }
            "sunscorch_dunes" -> {
                2.2f + sin(x * 0.18f + z * 0.08f) * 1.6f + cos(z * 0.16f) * 0.8f
            }
            "obsidian_caldera" -> {
                val rim = max(0f, 5.8f - kotlin.math.abs(dist - 15f) * 0.45f)
                val craterDrop = if (dist < 8f) -2.4f else 0f
                rim + craterDrop + sin(x * 0.2f) * 0.5f
            }
            "phantom_atoll" -> {
                val ring = max(0f, 3.6f - kotlin.math.abs(dist - 18f) * 0.32f)
                ring + if (dist < 8f) 1.6f else 0f
            }
            "sunken_crown" -> {
                val terrace = if (dist < 10f) 4.2f else if (dist < 18f) 2.5f else 1.2f
                terrace + cos(x * 0.15f) * 0.5f
            }
            "sector9_blacksite" -> {
                if (dist < 25f) 2.6f + (if (dist < 10f) 1.2f else 0f) else 0.5f
            }
            "haven_cove" -> {
                1.6f + sin(x * 0.09f) * cos(z * 0.09f) * 0.9f
            }
            else -> {
                // Emerald Jungle & Apex Wilds
                2.0f + sin(x * 0.13f) * cos(z * 0.11f) * 1.6f + max(0f, (12f - dist) * 0.12f)
            }
        }
        return (islandMask * 2.2f + base * islandMask.coerceAtLeast(0f)) - 0.6f
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t.coerceIn(0f, 1f)
    }
}
