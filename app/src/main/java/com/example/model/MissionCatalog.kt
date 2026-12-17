package com.example.model

enum class MissionType(val label: String) {
    STORY("Story Chapter"),
    RESCUE("Rescue Mission"),
    FRIENDSHIP("Friendship Bond"),
    EXPLORATION("Island Exploration"),
    BOAT_NAVAL("Ocean & Boat"),
    HUNT("Wildlife Hunt"),
    CRAFT_BUILD("Camp & Gear")
}

data class MissionDef(
    val id: String,
    val title: String,
    val description: String,
    val type: MissionType,
    val islandId: String,
    val targetAction: String, // "GATHER", "HUNT", "TALK", "TAME", "BUILD", "CRAFT", "SAIL", "EXPLORE", "DEFEND"
    val targetCount: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val unlockReward: String = ""
)

object MissionCatalog {
    private val storyMissions = listOf(
        MissionDef("m_001", "First Footfall", "Gather timber & berries on Emerald Jungle to secure your landing camp.", MissionType.STORY, "emerald_jungle", "GATHER", 3, 45, 60, "Unlocks Recurve Bow crafting"),
        MissionDef("m_002", "The Missing Explorer", "Locate and speak with stranded cartographer Elena Vance near the jungle ridge.", MissionType.RESCUE, "emerald_jungle", "TALK", 1, 60, 80, "Elena Vance joins camp"),
        MissionDef("m_003", "Loyal Stray", "Rescue and tame Koda the Shepherd Dog prowling near the shipwreck cove.", MissionType.RESCUE, "emerald_jungle", "TAME", 1, 55, 80, "Adopt Koda as loyal pet"),
        MissionDef("m_004", "Patch the Skiff", "Build a Coastal Dock or reinforce your Wooden Raft to cross open water.", MissionType.BOAT_NAVAL, "emerald_jungle", "BUILD", 1, 70, 90, "Unlocks Ocean Voyages"),
        MissionDef("m_005", "Predator Watch", "Hunt hostile wild boars or raiders threatening the southern beach.", MissionType.HUNT, "emerald_jungle", "HUNT", 3, 75, 100, "Unlocks Frostpeak Ridge route"),
        MissionDef("m_006", "Cold Trail", "Sail to Frostpeak Ridge and locate alpine hunter Marcus Thorne.", MissionType.RESCUE, "frostpeak_ridge", "TALK", 1, 90, 120, "Marcus Thorne friendship"),
        MissionDef("m_007", "Pack of One", "Gain the trust of Arctic Wolf Ghost near the frozen pines.", MissionType.FRIENDSHIP, "frostpeak_ridge", "TAME", 1, 95, 130, "Adopt Ghost the Arctic Wolf"),
        MissionDef("m_008", "Desert Crash Site", "Explore Sunscorch Dunes and help bush pilot Priya Nair recover turbine parts.", MissionType.RESCUE, "sunscorch_dunes", "TALK", 1, 110, 150, "Unlocks Trail Dirt Bike"),
        MissionDef("m_009", "Sandstorm Engine", "Repair or craft an all-terrain vehicle to cross the canyon.", MissionType.CRAFT_BUILD, "sunscorch_dunes", "CRAFT", 1, 120, 160, "Unlocks ATV & Jeep blueprints"),
        MissionDef("m_010", "Silent Bunker", "Investigate the underground bunker on Phantom Atoll and rescue Sgt. Mateo Cruz.", MissionType.STORY, "phantom_atoll", "EXPLORE", 2, 140, 190, "Mateo Cruz joins squad"),
        MissionDef("m_011", "Sulfur & Magma", "Aid volcanologist Dr. Aris Chen inside Obsidian Caldera's vent field.", MissionType.RESCUE, "obsidian_caldera", "TALK", 1, 150, 210, "Dr. Aris Chen triage perk"),
        MissionDef("m_012", "Ghost Galleon", "Dive sunken shipwrecks near Sunken Crown Isle with Captain Zara.", MissionType.BOAT_NAVAL, "sunken_crown", "SAIL", 2, 165, 230, "Adopt Pip the Macaw"),
        MissionDef("m_013", "Crown Vault", "Uncover the ancient treasure chamber beneath Sunken Crown's golden temple.", MissionType.EXPLORATION, "sunken_crown", "EXPLORE", 2, 180, 250, "200 Frontier Credits"),
        MissionDef("m_014", "Heart of the Wilds", "Work with tracker Soren Lindqvist to calm Apex Wilds predators.", MissionType.FRIENDSHIP, "apex_wilds", "HUNT", 4, 200, 280, "Adopt Milo the Monkey"),
        MissionDef("m_015", "Safe Harbor", "Expand Haven Cove settlement buildings so rescued survivors thrive.", MissionType.CRAFT_BUILD, "haven_cove", "BUILD", 2, 160, 240, "Adopt Reef the Sea Otter"),
        MissionDef("m_016", "Signal in the Dark", "Infiltrate Sector-9 Black Site and meet Dr. Nadia Volkov.", MissionType.STORY, "sector9_blacksite", "TALK", 1, 240, 320, "Unlocks Sector-9 Pulse Rifle"),
        MissionDef("m_017", "Breach Sector-9", "Disable defense drones and uncover the Frontier Anomaly underground lab.", MissionType.STORY, "sector9_blacksite", "EXPLORE", 3, 280, 380, "Unlocks Aegis Stealth Ship"),
        MissionDef("m_018", "Dawn on the Frontier", "Defend Haven Cove from the final raider fleet alongside your friends and pets.", MissionType.STORY, "haven_cove", "DEFEND", 4, 400, 550, "Frontier Legend Title")
    )

    // Generate 90 rich frontier island contracts (10 per island) -> 108 total playable missions!
    private val frontierContracts: List<MissionDef> = buildList {
        val templates = listOf(
            Triple("Timber & Stone Run", "GATHER", MissionType.CRAFT_BUILD),
            Triple("Apex Predator Sweep", "HUNT", MissionType.HUNT),
            Triple("Hidden Bunker Recon", "EXPLORE", MissionType.EXPLORATION),
            Triple("Coastal Reef Patrol", "SAIL", MissionType.BOAT_NAVAL),
            Triple("Outpost Fortification", "BUILD", MissionType.CRAFT_BUILD),
            Triple("Gear Forge Contract", "CRAFT", MissionType.CRAFT_BUILD),
            Triple("Perimeter Defense", "DEFEND", MissionType.STORY),
            Triple("Supply Cache Search", "EXPLORE", MissionType.EXPLORATION),
            Triple("Deep Water Salvage", "SAIL", MissionType.BOAT_NAVAL),
            Triple("Camp Morale Check", "TALK", MissionType.FRIENDSHIP)
        )
        var counter = 19
        WorldCatalog.islands.forEach { island ->
            templates.forEachIndexed { idx, (titlePrefix, action, type) ->
                val id = "m_${counter.toString().padStart(3, '0')}"
                val count = if (action == "TALK") 1 else (2 + (idx % 3))
                val tierBonus = (island.hazardLevel + 1) * 20
                add(
                    MissionDef(
                        id = id,
                        title = "${island.name}: $titlePrefix",
                        description = "Complete $count $titlePrefix objectives on ${island.name} to strengthen the frontier.",
                        type = type,
                        islandId = island.id,
                        targetAction = action,
                        targetCount = count,
                        rewardCoins = 45 + tierBonus + idx * 5,
                        rewardXp = 60 + tierBonus + idx * 8
                    )
                )
                counter++
            }
        }
    }

    val allMissions: List<MissionDef> = storyMissions + frontierContracts

    fun missionById(id: String): MissionDef = allMissions.firstOrNull { it.id == id } ?: allMissions.first()
}
