package com.example

import com.example.engine.MeshBuilder
import com.example.engine.WorldSimulation
import com.example.model.GameState
import com.example.model.MissionCatalog
import com.example.model.SaveSlot
import com.example.model.WorldCatalog
import com.example.model.toFirestoreWriteMap
import com.example.model.toGameState
import com.example.ui.formatPhoneE164
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun phoneFormattingValidatesE164() {
    assertEquals("+9779812345678", formatPhoneE164("+977", "981-234-5678"))
    assertEquals("+15551234567", formatPhoneE164("1", "(555) 123-4567"))
    assertNull(formatPhoneE164("+", "12345"))
    assertNull(formatPhoneE164("+1", "123"))
  }

  @Test
  fun allIslandsLoadAndGenerateValid3DMeshes() {
    val sim = WorldSimulation()
    val state = GameState()
    val cube = MeshBuilder.buildUnitCube()
    val cone = MeshBuilder.buildCone()
    val cyl = MeshBuilder.buildCylinder()
    val ocean = MeshBuilder.buildOceanPlane()
    assertTrue(cube.vertexCount > 0)
    assertTrue(cone.vertexCount > 0)
    assertTrue(cyl.vertexCount > 0)
    assertTrue(ocean.vertexCount > 0)

    WorldCatalog.islands.forEach { island ->
      sim.loadIsland(island.id, state)
      val terrain = MeshBuilder.buildIslandTerrain(sim, island.id)
      assertTrue("Terrain empty for ${island.id}", terrain.vertexCount > 0)
      assertTrue("Entities empty for ${island.id}", sim.entities.isNotEmpty())
      sim.inputMoveX = 0.5f
      sim.inputMoveY = 0.5f
      sim.step(0.016f, state)
      assertTrue("Player Y became NaN on ${island.id}", !sim.playerY.isNaN())
    }
  }

  @Test
  fun missionsCatalogAndSerializationAreValid() {
    assertEquals(108, MissionCatalog.allMissions.size)
    val islandIds = WorldCatalog.islands.map { it.id }.toSet()
    MissionCatalog.allMissions.forEach { m ->
      assertTrue("Invalid island ${m.islandId}", islandIds.contains(m.islandId))
      assertTrue("Non-positive count for ${m.id}", m.targetCount > 0)
    }

    val state = SaveSlot(id = "slot_main", userId = "u1").toGameState()
    val map = state.toFirestoreWriteMap("u1", includeCreatedAt = true)
    assertEquals("u1", map["userId"])
    assertEquals("emerald_jungle", map["islandId"])
    assertEquals(34, map.size)
  }
}
