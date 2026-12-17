package com.example.model

enum class BiomeType {
    TROPICAL_JUNGLE,
    SNOW_MOUNTAIN,
    DESERT_DUNES,
    VOLCANIC_CALDERA,
    ABANDONED_ATOLL,
    ANCIENT_TREASURE,
    DANGEROUS_WILDS,
    MILITARY_RESEARCH,
    PEACEFUL_HAVEN
}

enum class WeatherType(val label: String, val stormIntensity: Float) {
    CLEAR("Clear Skies", 0.0f),
    RAIN("Tropical Rain", 0.45f),
    STORM("Ocean Gale", 0.95f),
    FOG("Dense Mist", 0.3f),
    ASH("Volcanic Ash", 0.65f)
}

enum class CompanionTask(val label: String) {
    IDLE("At Camp"),
    SQUAD("In Squad"),
    GATHER("Gather Resources"),
    HUNT("Hunt Wildlife"),
    REPAIR("Repair Fleet"),
    FARM("Tend Farms"),
    GUARD("Guard Settlement")
}

enum class PetCommand(val label: String) {
    FOLLOW("Follow"),
    SCOUT("Detect Loot & Enemies"),
    ATTACK("Protect & Attack"),
    STAY("Stay at Camp")
}

enum class WeaponCategory { MELEE, BOW, PISTOL, RIFLE, SHOTGUN, SNIPER, SPECIAL }

enum class CraftCategory { WEAPON, ARMOR, TOOL, VEHICLE, BOAT, BUILDING, SUPPLY }

data class IslandDef(
    val id: String,
    val name: String,
    val subtitle: String,
    val biome: BiomeType,
    val hazardLevel: Int,
    val description: String,
    val secretLore: String,
    val nativeCompanionId: String?,
    val nativePetId: String?,
    val unlockCostCoins: Int,
    val groundRgb: Triple<Float, Float, Float>,
    val peakRgb: Triple<Float, Float, Float>,
    val waterRgb: Triple<Float, Float, Float>,
    val fogRgb: Triple<Float, Float, Float>,
    val primaryResources: List<String>
)

data class CompanionDef(
    val id: String,
    val name: String,
    val role: String,
    val homeIslandId: String,
    val personality: String,
    val backstory: String,
    val abilityName: String,
    val abilityDesc: String,
    val dialogueLines: List<String>,
    val giftResource: String,
    val coatRgb: Triple<Float, Float, Float>
)

data class PetDef(
    val id: String,
    val species: String,
    val defaultName: String,
    val homeIslandId: String,
    val perkName: String,
    val perkDesc: String,
    val favoriteFood: String,
    val modelType: String,
    val furRgb: Triple<Float, Float, Float>
)

data class WeaponDef(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val baseDamage: Int,
    val range: Float,
    val fireRateSec: Float,
    val description: String,
    val craftCost: Map<String, Int>,
    val unlockLevel: Int
)

data class VehicleDef(
    val id: String,
    val name: String,
    val kind: String, // "GROUND" or "AIR"
    val maxSpeed: Float,
    val armor: Int,
    val description: String,
    val repairCost: Map<String, Int>,
    val bodyRgb: Triple<Float, Float, Float>
)

data class BoatDef(
    val id: String,
    val name: String,
    val speedKnots: Float,
    val maxHull: Int,
    val stormResistance: Float,
    val description: String,
    val buildCost: Map<String, Int>,
    val hullRgb: Triple<Float, Float, Float>
)

data class BuildingDef(
    val id: String,
    val name: String,
    val description: String,
    val benefitText: String,
    val baseCost: Map<String, Int>,
    val maxLevel: Int = 4
)

data class CompanionState(
    val friendship: Int = 0,
    val recruited: Boolean = false,
    val task: CompanionTask = CompanionTask.IDLE
)

data class PetState(
    val customName: String = "",
    val tamed: Boolean = false,
    val hunger: Int = 85,
    val happiness: Int = 85,
    val level: Int = 1,
    val command: PetCommand = PetCommand.FOLLOW
)

data class TransportState(
    val condition: Int = 100,
    val fuel: Int = 100,
    val repaired: Boolean = false,
    val upgradeLevel: Int = 1,
    val paintIndex: Int = 0
)

data class GameState(
    val slotId: String = "slot_main",
    val slotName: String = "Main Expedition",
    val islandId: String = "emerald_jungle",
    val dayCount: Int = 1,
    val timeOfDay: Float = 8.5f,
    val weather: WeatherType = WeatherType.CLEAR,
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val hunger: Float = 94f,
    val thirst: Float = 92f,
    val stamina: Float = 100f,
    val oxygen: Float = 100f,
    val armorTier: Int = 0,
    val level: Int = 1,
    val xp: Int = 0,
    val coins: Int = 80,
    val equippedWeaponId: String = "survival_knife",
    val activePetId: String = "",
    val activeVehicleId: String = "",
    val activeBoatId: String = "wooden_raft",
    val activeCompanionIds: List<String> = emptyList(),
    val unlockedIslands: List<String> = listOf("emerald_jungle"),
    val unlockedWeapons: List<String> = listOf("survival_knife", "recurve_bow"),
    val weaponLevels: Map<String, Int> = mapOf("survival_knife" to 1, "recurve_bow" to 1),
    val unlockedVehicles: List<String> = emptyList(),
    val vehicleStatus: Map<String, TransportState> = emptyMap(),
    val unlockedBoats: List<String> = listOf("wooden_raft"),
    val boatStatus: Map<String, TransportState> = mapOf("wooden_raft" to TransportState(100, 100, true)),
    val resources: Map<String, Int> = mapOf(
        "wood" to 16,
        "stone" to 10,
        "herbs" to 5,
        "berries" to 6,
        "water" to 5,
        "scrap" to 6,
        "meat" to 3,
        "fish" to 2,
        "ore" to 3,
        "fuel" to 4,
        "relics" to 0
    ),
    val companions: Map<String, CompanionState> = mapOf(
        "elena_vance" to CompanionState(friendship = 25, recruited = false, task = CompanionTask.IDLE)
    ),
    val pets: Map<String, PetState> = emptyMap(),
    val buildings: Map<String, Int> = mapOf("shelter" to 1),
    val completedMissions: List<String> = emptyList(),
    val activeMissionId: String = "m_001",
    val activeMissionProgress: Int = 0
)

object WorldCatalog {
    val islands: List<IslandDef> = listOf(
        IslandDef(
            id = "emerald_jungle",
            name = "Emerald Jungle",
            subtitle = "Tropical Canopy & Wreck Cove",
            biome = BiomeType.TROPICAL_JUNGLE,
            hazardLevel = 1,
            description = "Lush palm ridges, crystal lagoons, and the wreckage of your landing skiff. Ideal for building your first camp.",
            secretLore = "An overgrown radio relay points toward coordinates across the northern mist.",
            nativeCompanionId = "elena_vance",
            nativePetId = "dog_koda",
            unlockCostCoins = 0,
            groundRgb = Triple(0.18f, 0.50f, 0.24f),
            peakRgb = Triple(0.32f, 0.42f, 0.30f),
            waterRgb = Triple(0.05f, 0.48f, 0.56f),
            fogRgb = Triple(0.42f, 0.68f, 0.72f),
            primaryResources = listOf("wood", "berries", "herbs", "fish")
        ),
        IslandDef(
            id = "frostpeak_ridge",
            name = "Frostpeak Ridge",
            subtitle = "Snow-Capped Alpine Frontier",
            biome = BiomeType.SNOW_MOUNTAIN,
            hazardLevel = 2,
            description = "Glacial cliffs, frozen pine forests, and geothermal springs hiding survival caches.",
            secretLore = "Ice-locked supply pods carry Project Horizon markings.",
            nativeCompanionId = "marcus_thorne",
            nativePetId = "wolf_ghost",
            unlockCostCoins = 60,
            groundRgb = Triple(0.76f, 0.84f, 0.90f),
            peakRgb = Triple(0.92f, 0.96f, 1.0f),
            waterRgb = Triple(0.08f, 0.30f, 0.46f),
            fogRgb = Triple(0.68f, 0.78f, 0.88f),
            primaryResources = listOf("wood", "ore", "meat", "scrap")
        ),
        IslandDef(
            id = "sunscorch_dunes",
            name = "Sunscorch Dunes",
            subtitle = "Arid Badlands & Oasis",
            biome = BiomeType.DESERT_DUNES,
            hazardLevel = 2,
            description = "Sweeping sandstone canyons, sun-bleached ruins, and a buried airstrip with salvagable vehicles.",
            secretLore = "Solar obelisks hum with subterranean power conduits.",
            nativeCompanionId = "priya_nair",
            nativePetId = "cat_lynx",
            unlockCostCoins = 100,
            groundRgb = Triple(0.80f, 0.66f, 0.38f),
            peakRgb = Triple(0.64f, 0.44f, 0.28f),
            waterRgb = Triple(0.09f, 0.52f, 0.60f),
            fogRgb = Triple(0.84f, 0.74f, 0.54f),
            primaryResources = listOf("stone", "scrap", "fuel", "relics")
        ),
        IslandDef(
            id = "obsidian_caldera",
            name = "Obsidian Caldera",
            subtitle = "Volcanic Basalt & Sulfur Vents",
            biome = BiomeType.VOLCANIC_CALDERA,
            hazardLevel = 4,
            description = "Black basalt slopes glowing with magma fissures. Rich in rare ore and armored wreckage.",
            secretLore = "Thermal vents power a deep bunker beneath the eastern crater.",
            nativeCompanionId = "aris_chen",
            nativePetId = null,
            unlockCostCoins = 160,
            groundRgb = Triple(0.20f, 0.18f, 0.20f),
            peakRgb = Triple(0.75f, 0.24f, 0.09f),
            waterRgb = Triple(0.14f, 0.22f, 0.26f),
            fogRgb = Triple(0.35f, 0.22f, 0.20f),
            primaryResources = listOf("ore", "stone", "fuel", "scrap")
        ),
        IslandDef(
            id = "phantom_atoll",
            name = "Phantom Atoll",
            subtitle = "Mysterious Abandoned Island",
            biome = BiomeType.ABANDONED_ATOLL,
            hazardLevel = 3,
            description = "Fog-drenched barracks, rusted radar arrays, and sealed underground hatches.",
            secretLore = "Recovered logs reveal why the entire research garrison vanished overnight.",
            nativeCompanionId = "mateo_cruz",
            nativePetId = null,
            unlockCostCoins = 140,
            groundRgb = Triple(0.26f, 0.34f, 0.30f),
            peakRgb = Triple(0.38f, 0.42f, 0.40f),
            waterRgb = Triple(0.08f, 0.26f, 0.32f),
            fogRgb = Triple(0.45f, 0.52f, 0.54f),
            primaryResources = listOf("scrap", "fuel", "relics", "ore")
        ),
        IslandDef(
            id = "sunken_crown",
            name = "Sunken Crown Isle",
            subtitle = "Ancient Treasure & Shipwrecks",
            biome = BiomeType.ANCIENT_TREASURE,
            hazardLevel = 3,
            description = "Golden temple terraces surrounded by reef shipwrecks and underwater treasure vaults.",
            secretLore = "The Crown Vault holds centuries-old navigation charts of the frontier.",
            nativeCompanionId = "captain_zara",
            nativePetId = "parrot_pip",
            unlockCostCoins = 180,
            groundRgb = Triple(0.36f, 0.56f, 0.28f),
            peakRgb = Triple(0.74f, 0.62f, 0.32f),
            waterRgb = Triple(0.06f, 0.58f, 0.64f),
            fogRgb = Triple(0.66f, 0.76f, 0.72f),
            primaryResources = listOf("relics", "fish", "wood", "stone")
        ),
        IslandDef(
            id = "apex_wilds",
            name = "Apex Wilds",
            subtitle = "Dangerous Predator Sanctuary",
            biome = BiomeType.DANGEROUS_WILDS,
            hazardLevel = 5,
            description = "Towering redwood jungles prowled by apex beasts and rich in medicinal flora.",
            secretLore = "Bioluminescent spores point to genetic containment experiments.",
            nativeCompanionId = "soren_lindqvist",
            nativePetId = "monkey_milo",
            unlockCostCoins = 220,
            groundRgb = Triple(0.14f, 0.36f, 0.16f),
            peakRgb = Triple(0.28f, 0.34f, 0.22f),
            waterRgb = Triple(0.06f, 0.36f, 0.34f),
            fogRgb = Triple(0.30f, 0.44f, 0.36f),
            primaryResources = listOf("meat", "herbs", "wood", "relics")
        ),
        IslandDef(
            id = "sector9_blacksite",
            name = "Sector-9 Black Site",
            subtitle = "Secret Military Research Island",
            biome = BiomeType.MILITARY_RESEARCH,
            hazardLevel = 5,
            description = "Fortified concrete seawalls, helipads, automated defense drones, and classified labs.",
            secretLore = "The central vault holds the truth behind the Frontier Anomaly and prototype gear.",
            nativeCompanionId = "nadia_volkov",
            nativePetId = null,
            unlockCostCoins = 280,
            groundRgb = Triple(0.28f, 0.31f, 0.34f),
            peakRgb = Triple(0.46f, 0.50f, 0.54f),
            waterRgb = Triple(0.06f, 0.20f, 0.30f),
            fogRgb = Triple(0.36f, 0.42f, 0.48f),
            primaryResources = listOf("scrap", "fuel", "ore", "relics")
        ),
        IslandDef(
            id = "haven_cove",
            name = "Haven Cove",
            subtitle = "Peaceful Survivor Settlement",
            biome = BiomeType.PEACEFUL_HAVEN,
            hazardLevel = 0,
            description = "A serene harbor protected by natural reefs where rescued survivors thrive, farm, and trade.",
            secretLore = "A beacon tower welcomes every lost boat home across the storm line.",
            nativeCompanionId = null,
            nativePetId = "otter_reef",
            unlockCostCoins = 90,
            groundRgb = Triple(0.26f, 0.62f, 0.34f),
            peakRgb = Triple(0.68f, 0.72f, 0.54f),
            waterRgb = Triple(0.10f, 0.64f, 0.72f),
            fogRgb = Triple(0.64f, 0.84f, 0.90f),
            primaryResources = listOf("berries", "fish", "herbs", "water")
        )
    )

    val companions: List<CompanionDef> = listOf(
        CompanionDef(
            id = "elena_vance",
            name = "Elena Vance",
            role = "Cartographer & Explorer",
            homeIslandId = "emerald_jungle",
            personality = "Warm, observant, fiercely resilient",
            backstory = "Shipwrecked charting magnetic anomalies across the archipelago before your squad washed ashore.",
            abilityName = "Pathfinder Instinct",
            abilityDesc = "+25% resource yield and reveals island ruins faster.",
            dialogueLines = listOf(
                "These palms hide pre-war survey markers. Stay sharp out there.",
                "With a sturdy boat, we can reach Frostpeak Ridge before the next squall.",
                "You kept me going when the rations ran dry. Whatever awaits in Sector-9, we face it together."
            ),
            giftResource = "herbs",
            coatRgb = Triple(0.24f, 0.58f, 0.52f)
        ),
        CompanionDef(
            id = "marcus_thorne",
            name = "Marcus Thorne",
            role = "Alpine Hunter",
            homeIslandId = "frostpeak_ridge",
            personality = "Stoic, protective, dry humor",
            backstory = "Former mountain ranger who survived two winters alone on Frostpeak Ridge.",
            abilityName = "Deadeye Volley",
            abilityDesc = "+30% squad ranged damage against wildlife and raiders.",
            dialogueLines = listOf(
                "Keep your bowstring dry and watch the wind on the ridge.",
                "Ghost found your scent a mile back. Wolves know who has iron in their spine.",
                "A good campfire and reliable allies beat any fortress."
            ),
            giftResource = "meat",
            coatRgb = Triple(0.42f, 0.48f, 0.56f)
        ),
        CompanionDef(
            id = "priya_nair",
            name = "Priya Nair",
            role = "Bush Pilot & Mechanic",
            homeIslandId = "sunscorch_dunes",
            personality = "Energetic, inventive, fearless",
            backstory = "Emergency-landed her reconnaissance plane in Sunscorch Dunes after a turbine failure.",
            abilityName = "Turbine Overdrive",
            abilityDesc = "-25% vehicle & boat fuel use and faster field repairs.",
            dialogueLines = listOf(
                "Give me six scrap plates and a wrench and I'll make anything fly!",
                "Check the sand ridges—there's an old ATV half-buried near the oasis.",
                "Once we patch that bush aircraft, the whole ocean is our runway."
            ),
            giftResource = "scrap",
            coatRgb = Triple(0.86f, 0.54f, 0.22f)
        ),
        CompanionDef(
            id = "aris_chen",
            name = "Dr. Aris Chen",
            role = "Volcanologist & Medic",
            homeIslandId = "obsidian_caldera",
            personality = "Analytical, compassionate, calm under pressure",
            backstory = "Left behind during the rushed evacuation of the Caldera geothermal station.",
            abilityName = "Field Triage",
            abilityDesc = "Passively regenerates squad health and reduces heat damage.",
            dialogueLines = listOf(
                "Obsidian ore is brittle until tempered—bring it to our workshop.",
                "Your vitals are stabilizing, Soldier. Don't forget hydration in this heat.",
                "The seismic pulses match a synthetic core under Sector-9."
            ),
            giftResource = "ore",
            coatRgb = Triple(0.76f, 0.82f, 0.86f)
        ),
        CompanionDef(
            id = "mateo_cruz",
            name = "Mateo Cruz",
            role = "Former Recon Sergeant",
            homeIslandId = "phantom_atoll",
            personality = "Disciplined, tactical, deeply loyal",
            backstory = "Sole survivor of Recon Team Bravo sent to investigate Phantom Atoll's silent bunker.",
            abilityName = "Perimeter Watch",
            abilityDesc = "+35% base defense rating and stuns nearby hostiles.",
            dialogueLines = listOf(
                "Good to see another friendly uniform on this cursed rock.",
                "Keep your watchtowers manned; raiders probe the beach after midnight.",
                "We never leave a comrade behind. Let's breach that bunker."
            ),
            giftResource = "fuel",
            coatRgb = Triple(0.32f, 0.42f, 0.28f)
        ),
        CompanionDef(
            id = "captain_zara",
            name = "Captain Zara",
            role = "Deep-Sea Navigator",
            homeIslandId = "sunken_crown",
            personality = "Bold, charismatic, adventurous",
            backstory = "Sailed the outer reefs for ten years mapping sunken galleons and secret coves.",
            abilityName = "Master Mariner",
            abilityDesc = "+30% boat speed, storm control, and shipwreck treasure finds.",
            dialogueLines = listOf(
                "A calm sea never made a captain—upgrade your hull before hitting open swells.",
                "Pip spots glinting chests long before sonar catches them.",
                "To Haven Cove and beyond, commander!"
            ),
            giftResource = "relics",
            coatRgb = Triple(0.68f, 0.24f, 0.30f)
        ),
        CompanionDef(
            id = "soren_lindqvist",
            name = "Soren Lindqvist",
            role = "Wildlife Tracker",
            homeIslandId = "apex_wilds",
            personality = "Gentle, patient, attuned to nature",
            backstory = "Dedicated years to rehabilitating island fauna after military sonar disrupted migration.",
            abilityName = "Pack Harmony",
            abilityDesc = "+40% pet combat power and faster animal taming.",
            dialogueLines = listOf(
                "Approach slowly—injured creatures remember kindness.",
                "Milo can climb supply towers no human can reach.",
                "Even Apex Wilds respects those who defend the balance."
            ),
            giftResource = "berries",
            coatRgb = Triple(0.40f, 0.56f, 0.30f)
        ),
        CompanionDef(
            id = "nadia_volkov",
            name = "Dr. Nadia Volkov",
            role = "Cybernetics & Signal Scientist",
            homeIslandId = "sector9_blacksite",
            personality = "Sharp, mysterious, determined to make amends",
            backstory = "Chief encryption architect of Sector-9 who leaked the distress signal that brought you here.",
            abilityName = "Override Protocol",
            abilityDesc = "Disables security drones and unlocks prototype weapons.",
            dialogueLines = listOf(
                "Stay out of the searchlights—I'll spoof the perimeter transponders.",
                "The Frontier Anomaly wasn't a weapon. It was a shelter shield gone rogue.",
                "Together we can shut down the core and make Haven Cove permanently safe."
            ),
            giftResource = "relics",
            coatRgb = Triple(0.32f, 0.56f, 0.78f)
        )
    )

    val pets: List<PetDef> = listOf(
        PetDef(
            id = "dog_koda",
            species = "Island Shepherd Dog",
            defaultName = "Koda",
            homeIslandId = "emerald_jungle",
            perkName = "Danger Bark",
            perkDesc = "Detects nearby raiders & predators and guards you in melee.",
            favoriteFood = "meat",
            modelType = "QUADRUPED",
            furRgb = Triple(0.74f, 0.52f, 0.28f)
        ),
        PetDef(
            id = "wolf_ghost",
            species = "Arctic Timber Wolf",
            defaultName = "Ghost",
            homeIslandId = "frostpeak_ridge",
            perkName = "Frost Fang",
            perkDesc = "High combat damage and tracks wounded prey across snow.",
            favoriteFood = "meat",
            modelType = "QUADRUPED",
            furRgb = Triple(0.86f, 0.90f, 0.95f)
        ),
        PetDef(
            id = "cat_lynx",
            species = "Dune Lynx Cat",
            defaultName = "Lynx",
            homeIslandId = "sunscorch_dunes",
            perkName = "Night Prowler",
            perkDesc = "Finds hidden scrap caches and boosts stamina recovery.",
            favoriteFood = "fish",
            modelType = "QUADRUPED",
            furRgb = Triple(0.82f, 0.64f, 0.36f)
        ),
        PetDef(
            id = "parrot_pip",
            species = "Scarlet Macaw",
            defaultName = "Pip",
            homeIslandId = "sunken_crown",
            perkName = "Sky Scout",
            perkDesc = "Circles overhead to reveal buried treasures and shipwrecks.",
            favoriteFood = "berries",
            modelType = "BIRD",
            furRgb = Triple(0.90f, 0.24f, 0.22f)
        ),
        PetDef(
            id = "monkey_milo",
            species = "Capuchin Monkey",
            defaultName = "Milo",
            homeIslandId = "apex_wilds",
            perkName = "Nimble Scavenger",
            perkDesc = "Harvests extra fruit, herbs, and picks locked crates.",
            favoriteFood = "berries",
            modelType = "PRIMATE",
            furRgb = Triple(0.48f, 0.34f, 0.22f)
        ),
        PetDef(
            id = "otter_reef",
            species = "Harbor Sea Otter",
            defaultName = "Reef",
            homeIslandId = "haven_cove",
            perkName = "Pearl Diver",
            perkDesc = "Extends underwater oxygen and retrieves sunken ocean loot.",
            favoriteFood = "fish",
            modelType = "QUADRUPED",
            furRgb = Triple(0.42f, 0.32f, 0.26f)
        )
    )

    val weapons: List<WeaponDef> = listOf(
        WeaponDef("survival_knife", "Survival Knife", WeaponCategory.MELEE, 16, 2.8f, 0.45f, "Reliable carbon blade for close defense and harvesting.", mapOf("scrap" to 2), 1),
        WeaponDef("jungle_machete", "Jungle Machete", WeaponCategory.MELEE, 26, 3.2f, 0.55f, "Heavy bushcraft blade that slices brush and predators.", mapOf("wood" to 4, "scrap" to 5), 1),
        WeaponDef("combat_axe", "Tactical Tomahawk", WeaponCategory.MELEE, 36, 3.4f, 0.65f, "Balanced steel axe effective against armor and timber.", mapOf("wood" to 5, "ore" to 5), 2),
        WeaponDef("recurve_bow", "Recurve Bow", WeaponCategory.BOW, 28, 16f, 0.85f, "Silent wooden bow for hunting without alerting camps.", mapOf("wood" to 6, "herbs" to 2), 1),
        WeaponDef("compound_bow", "Apex Compound Bow", WeaponCategory.BOW, 46, 20f, 0.75f, "High-tension carbon limbs with razor broadhead arrows.", mapOf("wood" to 8, "ore" to 6, "scrap" to 4), 3),
        WeaponDef("tactical_pistol", "Frontier 9mm Pistol", WeaponCategory.PISTOL, 32, 18f, 0.40f, "Lightweight sidearm with crisp sight picture.", mapOf("scrap" to 8, "ore" to 4), 2),
        WeaponDef("hunting_rifle", "Bolt Hunting Rifle", WeaponCategory.RIFLE, 54, 26f, 1.05f, "Long-barrel chambered rifle built for mountain game.", mapOf("wood" to 6, "ore" to 8, "scrap" to 6), 3),
        WeaponDef("combat_shotgun", "Breacher Shotgun", WeaponCategory.SHOTGUN, 68, 10f, 0.95f, "Devastating close-quarters scattergun.", mapOf("scrap" to 12, "ore" to 8), 4),
        WeaponDef("assault_carbine", "Vanguard Carbine", WeaponCategory.RIFLE, 44, 22f, 0.25f, "Rapid-fire expedition rifle for hostile islands.", mapOf("scrap" to 14, "ore" to 12, "fuel" to 2), 5),
        WeaponDef("sniper_rifle", "Longbow .338 Sniper", WeaponCategory.SNIPER, 96, 36f, 1.40f, "Precision optics for neutralizing distant threats.", mapOf("scrap" to 16, "ore" to 16, "relics" to 2), 6),
        WeaponDef("pulse_rifle", "Sector-9 Pulse Rifle", WeaponCategory.SPECIAL, 118, 28f, 0.30f, "Experimental arc-plasma rifle salvaged from Sector-9.", mapOf("scrap" to 20, "ore" to 18, "relics" to 6), 7)
    )

    val vehicles: List<VehicleDef> = listOf(
        VehicleDef("dirt_bike", "Trail Dirt Motorcycle", "GROUND", 14.5f, 60, "Nimble two-wheeler for narrow jungle trails.", mapOf("scrap" to 10, "fuel" to 3), Triple(0.85f, 0.36f, 0.14f)),
        VehicleDef("quad_atv", "Outlander ATV", "GROUND", 13.0f, 85, "All-terrain quad with rugged suspension for dunes and snow.", mapOf("scrap" to 12, "ore" to 4, "fuel" to 4), Triple(0.24f, 0.54f, 0.32f)),
        VehicleDef("offroad_jeep", "Frontier 4x4 Jeep", "GROUND", 14.0f, 120, "Classic open-top off-roader with winch and roof rack.", mapOf("scrap" to 16, "ore" to 8, "fuel" to 5), Triple(0.32f, 0.42f, 0.26f)),
        VehicleDef("pickup_truck", "Heavy Hauler Pickup", "GROUND", 12.5f, 150, "High-capacity utility truck for hauling base timber.", mapOf("scrap" to 20, "ore" to 10, "fuel" to 6), Triple(0.62f, 0.24f, 0.20f)),
        VehicleDef("armored_recon", "Armored Recon APC", "GROUND", 11.5f, 240, "Reinforced exploration vehicle impervious to light arms.", mapOf("scrap" to 28, "ore" to 18, "fuel" to 8), Triple(0.34f, 0.38f, 0.42f)),
        VehicleDef("utility_heli", "Huey Rescue Helicopter", "AIR", 18.0f, 180, "Vertical-takeoff rotorcraft for rapid island recon.", mapOf("scrap" to 32, "ore" to 20, "fuel" to 12, "relics" to 3), Triple(0.20f, 0.46f, 0.58f)),
        VehicleDef("bush_aircraft", "Frontier Bush Aircraft", "AIR", 22.0f, 160, "Twin-prop seaplane capable of crossing the archipelago.", mapOf("scrap" to 36, "ore" to 22, "fuel" to 14, "relics" to 4), Triple(0.88f, 0.68f, 0.20f))
    )

    val boats: List<BoatDef> = listOf(
        BoatDef("wooden_raft", "Lashed Wooden Raft", 6.5f, 70, 0.25f, "Simple log raft propelled by paddle and coastal currents.", mapOf("wood" to 8), Triple(0.55f, 0.38f, 0.22f)),
        BoatDef("fishing_boat", "Timber Fishing Boat", 9.0f, 110, 0.45f, "Steady outboard skiff ideal for reef angling.", mapOf("wood" to 14, "scrap" to 6), Triple(0.76f, 0.72f, 0.64f)),
        BoatDef("sailboat", "Horizon Sailboat", 11.0f, 140, 0.60f, "Wind-harnessing sloop with zero fuel burn under steady breeze.", mapOf("wood" to 18, "herbs" to 6, "scrap" to 8), Triple(0.92f, 0.94f, 0.96f)),
        BoatDef("motorboat", "Utility Motorboat", 12.5f, 150, 0.65f, "Dependable twin-prop boat for island supply runs.", mapOf("wood" to 12, "scrap" to 14, "fuel" to 4), Triple(0.26f, 0.48f, 0.66f)),
        BoatDef("speedboat", "Interceptor Speedboat", 16.5f, 130, 0.55f, "High-speed fiberglass hull built to outrun storms.", mapOf("scrap" to 18, "ore" to 8, "fuel" to 6), Triple(0.86f, 0.24f, 0.20f)),
        BoatDef("rescue_boat", "Coast Rescue Cutter", 14.0f, 210, 0.85f, "Self-righting orange rescue boat built for hurricane waves.", mapOf("scrap" to 24, "ore" to 12, "fuel" to 6), Triple(0.95f, 0.46f, 0.12f)),
        BoatDef("exploration_boat", "Atlas Exploration Vessel", 13.5f, 260, 0.90f, "Mobile sea base equipped with dive crane and sonar.", mapOf("scrap" to 30, "ore" to 18, "wood" to 16, "relics" to 2), Triple(0.22f, 0.36f, 0.48f)),
        BoatDef("advanced_ship", "Aegis Stealth Trimaran", 19.0f, 320, 0.98f, "Advanced armored ocean ship forged with Sector-9 tech.", mapOf("scrap" to 38, "ore" to 26, "fuel" to 12, "relics" to 6), Triple(0.20f, 0.24f, 0.28f))
    )

    val buildings: List<BuildingDef> = listOf(
        BuildingDef("shelter", "Survivor Shelter", "Reinforced timber cabin for resting and storm protection.", "+15 Max Health & camp healing per level.", mapOf("wood" to 10, "stone" to 6)),
        BuildingDef("houses", "Settlement Houses", "Cozy quarters that expand village capacity for rescued friends.", "+2 Squad & Village capacity per level.", mapOf("wood" to 14, "stone" to 10)),
        BuildingDef("farm", "Hydroponic Farm & Garden", "Cultivates berries, herbs, and clean water.", "Produces food, herbs & water every harvest.", mapOf("wood" to 10, "herbs" to 6, "water" to 4)),
        BuildingDef("workshop", "Frontier Workshop", "Fabrication bench for guns, armor, and engine tuning.", "Unlocks higher weapon & armor crafting tiers.", mapOf("wood" to 12, "scrap" to 10, "ore" to 6)),
        BuildingDef("storage", "Supply Storage Room", "Weatherproof depot for fuel drums, ore, and relics.", "+20% bonus to gathered resources.", mapOf("wood" to 12, "stone" to 8, "scrap" to 6)),
        BuildingDef("dock", "Coastal Dock & Boat Garage", "Deep-water pier with drydock cranes for fleet repairs.", "Unlocks advanced boats & free hull repairs.", mapOf("wood" to 16, "scrap" to 10, "stone" to 8)),
        BuildingDef("watchtower", "Defense Watchtower", "Elevated sentry post guarding the community perimeter.", "+30 Base Defense per level against raiders.", mapOf("wood" to 14, "stone" to 12, "scrap" to 8))
    )

    fun islandById(id: String): IslandDef = islands.firstOrNull { it.id == id } ?: islands.first()
    fun companionById(id: String): CompanionDef? = companions.firstOrNull { it.id == id }
    fun petById(id: String): PetDef? = pets.firstOrNull { it.id == id }
    fun weaponById(id: String): WeaponDef = weapons.firstOrNull { it.id == id } ?: weapons.first()
    fun vehicleById(id: String): VehicleDef? = vehicles.firstOrNull { it.id == id }
    fun boatById(id: String): BoatDef = boats.firstOrNull { it.id == id } ?: boats.first()
    fun buildingById(id: String): BuildingDef? = buildings.firstOrNull { it.id == id }
}
