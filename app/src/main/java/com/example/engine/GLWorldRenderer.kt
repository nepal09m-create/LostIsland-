package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.model.GameState
import com.example.model.WorldCatalog
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class GLWorldRenderer(
    private val sim: WorldSimulation,
    private val stateProvider: () -> GameState,
    private val onTickEvents: (Float, List<WorldEvent>) -> Unit
) : GLSurfaceView.Renderer {

    private var program = 0
    private var aPosLoc = -1
    private var aNormalLoc = -1
    private var aColorLoc = -1
    private var uMvpLoc = -1
    private var uModelLoc = -1
    private var uColorTintLoc = -1
    private var uUseVertColorLoc = -1
    private var uLightDirLoc = -1
    private var uSunColorLoc = -1
    private var uAmbientColorLoc = -1
    private var uFogColorLoc = -1
    private var uCameraPosLoc = -1
    private var uAlphaLoc = -1

    private lateinit var cubeMesh: MeshData
    private lateinit var coneMesh: MeshData
    private lateinit var cylinderMesh: MeshData
    private lateinit var oceanMesh: MeshData
    private var terrainMesh: MeshData? = null
    private var loadedIslandId: String = ""

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program != 0) {
            aPosLoc = GLES20.glGetAttribLocation(program, "aPos")
            aNormalLoc = GLES20.glGetAttribLocation(program, "aNormal")
            aColorLoc = GLES20.glGetAttribLocation(program, "aColor")
            uMvpLoc = GLES20.glGetUniformLocation(program, "uMvp")
            uModelLoc = GLES20.glGetUniformLocation(program, "uModel")
            uColorTintLoc = GLES20.glGetUniformLocation(program, "uColorTint")
            uUseVertColorLoc = GLES20.glGetUniformLocation(program, "uUseVertColor")
            uLightDirLoc = GLES20.glGetUniformLocation(program, "uLightDir")
            uSunColorLoc = GLES20.glGetUniformLocation(program, "uSunColor")
            uAmbientColorLoc = GLES20.glGetUniformLocation(program, "uAmbientColor")
            uFogColorLoc = GLES20.glGetUniformLocation(program, "uFogColor")
            uCameraPosLoc = GLES20.glGetUniformLocation(program, "uCameraPos")
            uAlphaLoc = GLES20.glGetUniformLocation(program, "uAlpha")
        }

        cubeMesh = MeshBuilder.buildUnitCube()
        coneMesh = MeshBuilder.buildCone(10)
        cylinderMesh = MeshBuilder.buildCylinder(10)
        oceanMesh = MeshBuilder.buildOceanPlane()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.4f, 180f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        val state = stateProvider()
        if (loadedIslandId != state.islandId) {
            sim.loadIsland(state.islandId, state)
            terrainMesh = MeshBuilder.buildIslandTerrain(sim, state.islandId)
            loadedIslandId = state.islandId
        }

        val events = sim.step(dt, state)
        onTickEvents(dt, events)

        val island = WorldCatalog.islandById(state.islandId)
        val lighting = computeDayNightLighting(state.timeOfDay, state.weather.stormIntensity, island.fogRgb)
        val skyR = lighting.skyR
        val skyG = lighting.skyG
        val skyB = lighting.skyB
        val sunR = lighting.sunR
        val sunG = lighting.sunG
        val sunB = lighting.sunB
        val amb = lighting.amb

        GLES20.glClearColor(skyR, skyG, skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return
        GLES20.glUseProgram(program)

        // Third-person camera orbit around player
        val yawRad = Math.toRadians(sim.camYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(sim.camPitch.toDouble()).toFloat()
        val dist = when (sim.travelMode) {
            TravelMode.VEHICLE -> 14f
            TravelMode.AIRCRAFT -> 18f
            TravelMode.BOAT -> 15.5f
            else -> sim.camDistance
        }
        val camX = sim.playerX + sin(yawRad) * cos(pitchRad) * dist
        val camZ = sim.playerZ + cos(yawRad) * cos(pitchRad) * dist
        val camY = (sim.playerY + 1.8f + sin(pitchRad) * dist).coerceAtLeast(sim.terrainHeight(state.islandId, camX, camZ) + 1.2f)

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            sim.playerX, sim.playerY + 1.4f, sim.playerZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val sunAngle = ((state.timeOfDay - 6f) / 12f) * PI.toFloat()
        val lx = cos(sunAngle) * 0.7f
        val ly = abs(sin(sunAngle)).coerceAtLeast(0.22f)
        val lz = 0.5f

        GLES20.glUniform3f(uLightDirLoc, lx, ly, lz)
        GLES20.glUniform3f(uSunColorLoc, sunR, sunG, sunB)
        GLES20.glUniform3f(uAmbientColorLoc, amb, amb + 0.02f, amb + 0.05f)
        GLES20.glUniform3f(uFogColorLoc, skyR, skyG, skyB)
        GLES20.glUniform3f(uCameraPosLoc, camX, camY, camZ)
        GLES20.glUniform1f(uAlphaLoc, 1.0f)

        // 1. Draw Island Terrain
        terrainMesh?.let { mesh ->
            Matrix.setIdentityM(modelMatrix, 0)
            drawMesh(mesh, useVertColor = 1f, r = 1f, g = 1f, b = 1f)
        }

        // 2. Draw Animated World Entities, Companions, Pets, Player & Projectiles
        synchronized(sim.lock) {
            for (ent in sim.entities) {
                if (!ent.active) continue
                drawWorldEntity(ent, sim.simTimeSec)
            }

            for (comp in sim.companions) {
                drawHumanoid(
                    x = comp.x, y = comp.y, z = comp.z, yaw = comp.yaw,
                    anim = comp.animPhase, r = comp.r, g = comp.g, b = comp.b,
                    helmetR = 0.25f, helmetG = 0.30f, helmetB = 0.35f,
                    weaponFlash = 0f
                )
            }

            sim.activePet?.let { pet ->
                drawPet(pet.x, pet.y, pet.z, pet.yaw, pet.animPhase, pet.modelType, pet.r, pet.g, pet.b)
            }

            // Draw Player according to TravelMode
            when (sim.travelMode) {
                TravelMode.VEHICLE -> {
                    val veh = WorldCatalog.vehicleById(state.activeVehicleId)
                    drawVehicle(
                        sim.playerX, sim.playerY, sim.playerZ, sim.playerYaw,
                        sim.animPhase, veh?.bodyRgb ?: Triple(0.32f, 0.44f, 0.28f), isAir = false
                    )
                }
                TravelMode.AIRCRAFT -> {
                    val veh = WorldCatalog.vehicleById(state.activeVehicleId)
                    drawVehicle(
                        sim.playerX, sim.playerY, sim.playerZ, sim.playerYaw,
                        sim.simTimeSec * 18f, veh?.bodyRgb ?: Triple(0.88f, 0.68f, 0.20f), isAir = true
                    )
                }
                TravelMode.BOAT -> {
                    val boat = WorldCatalog.boatById(state.activeBoatId)
                    drawBoat(
                        sim.playerX, sim.playerY, sim.playerZ, sim.playerYaw,
                        sim.waveHeightAt(sim.playerX, sim.playerZ),
                        boat.id, boat.hullRgb
                    )
                }
                else -> {
                    val hitTint = sim.playerHitFlash
                    drawHumanoid(
                        x = sim.playerX, y = sim.playerY, z = sim.playerZ, yaw = sim.playerYaw,
                        anim = sim.animPhase,
                        r = 0.26f + hitTint * 0.7f, g = 0.44f * (1f - hitTint * 0.5f), b = 0.28f * (1f - hitTint * 0.5f),
                        helmetR = 0.20f, helmetG = 0.26f, helmetB = 0.22f,
                        weaponFlash = sim.muzzleFlash
                    )
                }
            }

            // Draw Projectiles
            for (proj in sim.projectiles) {
                drawBox(proj.x, proj.y, proj.z, 0f, 0.16f, 0.16f, 0.55f, proj.colorR, proj.colorG, proj.colorB)
            }
        }

        // 3. Draw Translucent Ocean Surface with Wave Bobbing
        GLES20.glUniform1f(uAlphaLoc, 0.80f)
        val waveBob = sim.waveHeightAt(sim.playerX, sim.playerZ) * 0.35f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, waveBob, 0f)
        drawMesh(
            oceanMesh,
            useVertColor = 0f,
            r = island.waterRgb.first,
            g = island.waterRgb.second,
            b = island.waterRgb.third
        )
        GLES20.glUniform1f(uAlphaLoc, 1.0f)
    }

    private fun drawWorldEntity(ent: WorldEntity, t: Float) {
        when (ent.kind) {
            EntityKind.TREE -> {
                drawCylinder(ent.x, ent.y + 1.4f, ent.z, 0.45f, 2.8f, 0.42f, 0.28f, 0.16f)
                drawCone(ent.x, ent.y + 3.4f, ent.z, 2.6f, 2.4f, ent.colorR, ent.colorG, ent.colorB)
                drawCone(ent.x, ent.y + 4.3f, ent.z, 1.9f, 1.8f, ent.colorR * 1.1f, ent.colorG * 1.1f, ent.colorB)
            }
            EntityKind.ROCK -> {
                drawBox(ent.x, ent.y + 0.6f, ent.z, 20f, 1.6f, 1.2f, 1.4f, ent.colorR, ent.colorG, ent.colorB)
                drawBox(ent.x + 0.5f, ent.y + 0.35f, ent.z - 0.3f, 55f, 1.0f, 0.8f, 0.9f, ent.colorR * 0.85f, ent.colorG * 0.85f, ent.colorB * 0.9f)
            }
            EntityKind.CRATE -> {
                val bob = sin(t * 2.5f + ent.x) * 0.08f
                drawBox(ent.x, ent.y + 0.55f + bob, ent.z, 15f, 1.05f, 1.05f, 1.05f, ent.colorR, ent.colorG, ent.colorB)
                drawBox(ent.x, ent.y + 1.3f + bob, ent.z, 0f, 0.18f, 0.5f, 0.18f, 1.0f, 0.85f, 0.25f)
            }
            EntityKind.BERRY_BUSH -> {
                drawCone(ent.x, ent.y + 0.55f, ent.z, 1.3f, 1.1f, ent.colorR, ent.colorG, ent.colorB)
                drawBox(ent.x + 0.35f, ent.y + 0.6f, ent.z + 0.25f, 0f, 0.22f, 0.22f, 0.22f, 0.92f, 0.18f, 0.28f)
                drawBox(ent.x - 0.30f, ent.y + 0.5f, ent.z - 0.20f, 0f, 0.20f, 0.20f, 0.20f, 0.92f, 0.18f, 0.28f)
            }
            EntityKind.CAMPFIRE -> {
                drawCylinder(ent.x, ent.y + 0.15f, ent.z, 1.5f, 0.25f, 0.35f, 0.35f, 0.38f)
                val flicker = 0.85f + sin(t * 14f) * 0.2f
                drawCone(ent.x, ent.y + 0.65f * flicker, ent.z, 0.65f, 1.1f * flicker, 1.0f, 0.52f, 0.12f)
            }
            EntityKind.BUNKER -> {
                drawBox(ent.x, ent.y + 1.1f, ent.z, 0f, 4.4f, 2.2f, 4.4f, 0.38f, 0.42f, 0.45f)
                drawBox(ent.x, ent.y + 2.3f, ent.z, 0f, 2.4f, 0.4f, 2.4f, 0.95f, 0.72f, 0.15f)
            }
            EntityKind.SHIPWRECK -> {
                drawBox(ent.x, ent.y + 0.6f, ent.z, 28f, 2.2f, 1.4f, 5.4f, 0.42f, 0.30f, 0.20f)
                drawCylinder(ent.x, ent.y + 2.1f, ent.z, 0.25f, 3.6f, 0.36f, 0.25f, 0.16f)
            }
            EntityKind.PEARL_DIVE, EntityKind.FISHING_SPOT -> {
                val pulse = 0.9f + sin(t * 3.5f) * 0.25f
                drawCylinder(ent.x, ent.y + 0.4f, ent.z, 1.4f * pulse, 0.15f, ent.colorR, ent.colorG, ent.colorB)
            }
            EntityKind.DOCK -> {
                drawBox(ent.x, ent.y + 0.35f, ent.z, 0f, 2.6f, 0.3f, 7.5f, 0.52f, 0.36f, 0.22f)
            }
            EntityKind.DOCKED_BOAT -> {
                drawBoat(ent.x, ent.y, ent.z, 20f, sim.waveHeightAt(ent.x, ent.z), ent.subId, Triple(ent.colorR, ent.colorG, ent.colorB))
            }
            EntityKind.PARKED_VEHICLE -> {
                drawVehicle(ent.x, ent.y, ent.z, -25f, 0f, Triple(ent.colorR, ent.colorG, ent.colorB), isAir = ent.subId.contains("heli") || ent.subId.contains("aircraft"))
            }
            EntityKind.NPC_SURVIVOR -> {
                drawHumanoid(ent.x, ent.y, ent.z, 180f, sin(t * 2f) * 0.3f, ent.colorR, ent.colorG, ent.colorB, 0.90f, 0.72f, 0.55f, 0f)
            }
            EntityKind.WILD_PET -> {
                drawPet(ent.x, ent.y, ent.z, t * 25f, t * 4f, "QUADRUPED", ent.colorR, ent.colorG, ent.colorB)
            }
            EntityKind.ENEMY -> {
                val flash = ent.hitFlash
                drawHumanoid(
                    ent.x, ent.y, ent.z, ent.yaw, t * 5f,
                    r = (ent.colorR + flash).coerceAtMost(1f),
                    g = ent.colorG * (1f - flash * 0.6f),
                    b = ent.colorB * (1f - flash * 0.6f),
                    helmetR = 0.85f, helmetG = 0.16f, helmetB = 0.16f,
                    weaponFlash = 0f
                )
            }
            EntityKind.BUILDING -> {
                drawBuilding(ent.x, ent.y, ent.z, ent.subId)
            }
        }
    }

    private fun drawBuilding(x: Float, y: Float, z: Float, bId: String) {
        when (bId) {
            "watchtower" -> {
                drawCylinder(x, y + 2.2f, z, 0.9f, 4.4f, 0.45f, 0.35f, 0.24f)
                drawBox(x, y + 4.8f, z, 0f, 2.4f, 1.4f, 2.4f, 0.65f, 0.52f, 0.34f)
                drawCone(x, y + 6.0f, z, 2.8f, 1.2f, 0.78f, 0.36f, 0.18f)
            }
            "farm" -> {
                drawBox(x, y + 0.18f, z, 0f, 3.6f, 0.35f, 3.6f, 0.38f, 0.26f, 0.16f)
                drawBox(x - 0.9f, y + 0.5f, z, 0f, 0.9f, 0.5f, 2.8f, 0.22f, 0.72f, 0.30f)
                drawBox(x + 0.9f, y + 0.5f, z, 0f, 0.9f, 0.5f, 2.8f, 0.26f, 0.78f, 0.34f)
            }
            else -> {
                drawBox(x, y + 1.1f, z, 0f, 3.2f, 2.2f, 3.0f, 0.62f, 0.48f, 0.34f)
                drawCone(x, y + 2.75f, z, 4.0f, 1.3f, 0.72f, 0.32f, 0.22f)
            }
        }
    }

    private fun drawHumanoid(
        x: Float, y: Float, z: Float, yaw: Float,
        anim: Float, r: Float, g: Float, b: Float,
        helmetR: Float, helmetG: Float, helmetB: Float,
        weaponFlash: Float
    ) {
        val swing = sin(anim) * 0.4f
        val rad = Math.toRadians(yaw.toDouble()).toFloat()
        val rx = cos(rad)
        val rz = -sin(rad)

        // Torso
        drawBox(x, y + 1.15f, z, yaw, 0.68f, 0.85f, 0.42f, r, g, b)
        // Head/Helmet
        drawBox(x, y + 1.82f, z, yaw, 0.46f, 0.46f, 0.46f, helmetR, helmetG, helmetB)
        // Legs
        drawBox(x - rx * 0.18f, y + 0.42f + abs(swing) * 0.12f, z - rz * 0.18f, yaw, 0.24f, 0.78f, 0.26f, 0.22f, 0.24f, 0.28f)
        drawBox(x + rx * 0.18f, y + 0.42f + abs(-swing) * 0.12f, z + rz * 0.18f, yaw, 0.24f, 0.78f, 0.26f, 0.22f, 0.24f, 0.28f)
        // Weapon / Arm
        val fx = -sin(rad) * 0.55f
        val fz = -cos(rad) * 0.55f
        drawBox(x + rx * 0.42f + fx * 0.4f, y + 1.22f, z + rz * 0.42f + fz * 0.4f, yaw, 0.18f, 0.20f, 0.72f, 0.18f, 0.20f, 0.22f)
        if (weaponFlash > 0.05f) {
            drawBox(x + rx * 0.42f + fx * 1.1f, y + 1.25f, z + rz * 0.42f + fz * 1.1f, yaw, 0.35f, 0.35f, 0.35f, 1f, 0.85f, 0.2f)
        }
    }

    private fun drawPet(x: Float, y: Float, z: Float, yaw: Float, anim: Float, modelType: String, r: Float, g: Float, b: Float) {
        if (modelType == "BIRD") {
            val flap = sin(anim * 1.8f) * 0.35f
            drawBox(x, y, z, yaw, 0.42f, 0.35f, 0.62f, r, g, b)
            drawBox(x - 0.45f, y + flap, z, yaw, 0.58f, 0.08f, 0.32f, 0.18f, 0.45f, 0.92f)
            drawBox(x + 0.45f, y + flap, z, yaw, 0.58f, 0.08f, 0.32f, 0.95f, 0.75f, 0.15f)
        } else {
            val hop = abs(sin(anim)) * 0.12f
            drawBox(x, y + 0.45f + hop, z, yaw, 0.48f, 0.42f, 0.82f, r, g, b)
            drawBox(x, y + 0.72f + hop, z, yaw, 0.36f, 0.34f, 0.38f, r * 1.08f, g * 1.08f, b * 1.08f)
        }
    }

    private fun drawVehicle(x: Float, y: Float, z: Float, yaw: Float, anim: Float, rgb: Triple<Float, Float, Float>, isAir: Boolean) {
        if (isAir) {
            drawBox(x, y + 0.9f, z, yaw, 1.5f, 1.1f, 3.6f, rgb.first, rgb.second, rgb.third)
            drawBox(x, y + 1.0f, z, yaw, 4.6f, 0.16f, 0.9f, 0.86f, 0.88f, 0.92f)
            drawBox(x, y + 1.65f, z, yaw + anim * 25f, 3.8f, 0.08f, 0.28f, 0.20f, 0.22f, 0.25f)
        } else {
            drawBox(x, y + 0.85f, z, yaw, 1.85f, 0.95f, 3.2f, rgb.first, rgb.second, rgb.third)
            drawBox(x, y + 1.48f, z, yaw, 1.55f, 0.65f, 1.7f, 0.18f, 0.24f, 0.30f)
            val rad = Math.toRadians(yaw.toDouble()).toFloat()
            val rx = cos(rad) * 0.95f
            val rz = -sin(rad) * 0.95f
            val fx = -sin(rad) * 1.05f
            val fz = -cos(rad) * 1.05f
            drawBox(x + rx + fx, y + 0.4f, z + rz + fz, yaw, 0.35f, 0.7f, 0.7f, 0.12f, 0.12f, 0.14f)
            drawBox(x - rx + fx, y + 0.4f, z - rz + fz, yaw, 0.35f, 0.7f, 0.7f, 0.12f, 0.12f, 0.14f)
            drawBox(x + rx - fx, y + 0.4f, z + rz - fz, yaw, 0.35f, 0.7f, 0.7f, 0.12f, 0.12f, 0.14f)
            drawBox(x - rx - fx, y + 0.4f, z - rz - fz, yaw, 0.35f, 0.7f, 0.7f, 0.12f, 0.12f, 0.14f)
        }
    }

    private fun drawBoat(x: Float, y: Float, z: Float, yaw: Float, wave: Float, boatId: String, rgb: Triple<Float, Float, Float>) {
        val bobY = y + wave * 0.5f + 0.25f
        drawBox(x, bobY, z, yaw, 1.9f, 0.55f, 4.2f, rgb.first, rgb.second, rgb.third)
        if (boatId == "sailboat") {
            drawCylinder(x, bobY + 1.8f, z, 0.18f, 3.4f, 0.55f, 0.38f, 0.22f)
            drawCone(x, bobY + 2.2f, z, 1.8f, 2.5f, 0.96f, 0.96f, 0.98f)
        } else if (boatId != "wooden_raft") {
            drawBox(x, bobY + 0.65f, z, yaw, 1.3f, 0.7f, 1.6f, 0.90f, 0.92f, 0.95f)
        }
    }

    private fun drawBox(x: Float, y: Float, z: Float, yaw: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(cubeMesh, 0f, r, g, b)
    }

    private fun drawCone(x: Float, y: Float, z: Float, diameter: Float, height: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, diameter, height, diameter)
        drawMesh(coneMesh, 0f, r, g, b)
    }

    private fun drawCylinder(x: Float, y: Float, z: Float, diameter: Float, height: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, diameter, height, diameter)
        drawMesh(cylinderMesh, 0f, r, g, b)
    }

    private fun drawMesh(mesh: MeshData, useVertColor: Float, r: Float, g: Float, b: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(uUseVertColorLoc, useVertColor)
        GLES20.glUniform3f(uColorTintLoc, r, g, b)

        val strideBytes = MeshBuilder.FLOATS_PER_VERTEX * 4
        val buf = mesh.buffer

        if (aPosLoc >= 0) {
            buf.position(0)
            GLES20.glEnableVertexAttribArray(aPosLoc)
            GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, strideBytes, buf)
        }

        if (aNormalLoc >= 0) {
            buf.position(3)
            GLES20.glEnableVertexAttribArray(aNormalLoc)
            GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, strideBytes, buf)
        }

        if (aColorLoc >= 0) {
            buf.position(6)
            GLES20.glEnableVertexAttribArray(aColorLoc)
            GLES20.glVertexAttribPointer(aColorLoc, 3, GLES20.GL_FLOAT, false, strideBytes, buf)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private data class LightingParams(
        val skyR: Float, val skyG: Float, val skyB: Float,
        val sunR: Float, val sunG: Float, val sunB: Float,
        val amb: Float
    )

    private fun computeDayNightLighting(hour: Float, storm: Float, fog: Triple<Float, Float, Float>): LightingParams {
        val daylight = when {
            hour in 7f..17f -> 1f
            hour in 5f..7f -> (hour - 5f) / 2f
            hour in 17f..19.5f -> 1f - ((hour - 17f) / 2.5f)
            else -> 0.14f
        }
        val dusk = if (hour in 5.5f..7.5f || hour in 17f..19f) 0.35f else 0f
        val stormDark = 1f - storm * 0.42f
        val skyR = (fog.first * daylight * stormDark + dusk * 0.45f + 0.04f).coerceIn(0.03f, 0.9f)
        val skyG = (fog.second * daylight * stormDark + dusk * 0.18f + 0.06f).coerceIn(0.04f, 0.9f)
        val skyB = (fog.third * daylight * stormDark + 0.12f).coerceIn(0.08f, 0.95f)
        val sunR = (0.98f * daylight + dusk * 0.3f).coerceIn(0.22f, 1f)
        val sunG = (0.90f * daylight + dusk * 0.1f).coerceIn(0.24f, 1f)
        val sunB = (0.80f * daylight + 0.15f).coerceIn(0.32f, 1f)
        return LightingParams(skyR, skyG, skyB, sunR, sunG, sunB, 0.24f + daylight * 0.24f)
    }

    private fun buildProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        if (vs == 0 || fs == 0) return 0
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link failed: ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val TAG = "GLWorldRenderer"

        private const val VERTEX_SHADER = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;

            uniform mat4 uMvp;
            uniform mat4 uModel;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vVertColor;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                mat3 normalMat = mat3(
                    uModel[0].xyz,
                    uModel[1].xyz,
                    uModel[2].xyz
                );
                vNormal = normalMat * aNormal;
                vVertColor = aColor;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vVertColor;

            uniform vec3 uColorTint;
            uniform float uUseVertColor;
            uniform vec3 uLightDir;
            uniform vec3 uSunColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uFogColor;
            uniform vec3 uCameraPos;
            uniform float uAlpha;

            void main() {
                vec3 baseColor = mix(uColorTint, vVertColor * uColorTint, uUseVertColor);
                vec3 norm = normalize(vNormal);
                float diff = max(dot(norm, normalize(uLightDir)), 0.0);
                vec3 lit = baseColor * (uAmbientColor + uSunColor * diff * 0.85);

                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp((dist - 28.0) / 85.0, 0.0, 0.88);
                vec3 finalRgb = mix(lit, uFogColor, fogFactor);
                gl_FragColor = vec4(finalRgb, uAlpha);
            }
        """
    }
}
