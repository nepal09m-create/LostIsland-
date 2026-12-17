package com.example.engine

import com.example.model.BiomeType
import com.example.model.WorldCatalog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

class MeshData(
    val buffer: FloatBuffer,
    val vertexCount: Int
)

object MeshBuilder {
    // Vertex stride: 9 floats (x, y, z, nx, ny, nz, r, g, b)
    const val FLOATS_PER_VERTEX = 9

    private fun toFloatBuffer(data: FloatArray): MeshData {
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data)
        fb.position(0)
        return MeshData(fb, data.size / FLOATS_PER_VERTEX)
    }

    fun buildUnitCube(): MeshData {
        val faces = arrayOf(
            // Front (+Z)
            floatArrayOf(-0.5f,-0.5f,0.5f, 0f,0f,1f,  0.5f,-0.5f,0.5f, 0f,0f,1f,  0.5f,0.5f,0.5f, 0f,0f,1f,
                         -0.5f,-0.5f,0.5f, 0f,0f,1f,  0.5f,0.5f,0.5f, 0f,0f,1f, -0.5f,0.5f,0.5f, 0f,0f,1f),
            // Back (-Z)
            floatArrayOf( 0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f,0.5f,-0.5f, 0f,0f,-1f,
                          0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f,0.5f,-0.5f, 0f,0f,-1f,  0.5f,0.5f,-0.5f, 0f,0f,-1f),
            // Right (+X)
            floatArrayOf( 0.5f,-0.5f,0.5f, 1f,0f,0f,  0.5f,-0.5f,-0.5f, 1f,0f,0f,  0.5f,0.5f,-0.5f, 1f,0f,0f,
                          0.5f,-0.5f,0.5f, 1f,0f,0f,  0.5f,0.5f,-0.5f, 1f,0f,0f,  0.5f,0.5f,0.5f, 1f,0f,0f),
            // Left (-X)
            floatArrayOf(-0.5f,-0.5f,-0.5f, -1f,0f,0f, -0.5f,-0.5f,0.5f, -1f,0f,0f, -0.5f,0.5f,0.5f, -1f,0f,0f,
                         -0.5f,-0.5f,-0.5f, -1f,0f,0f, -0.5f,0.5f,0.5f, -1f,0f,0f, -0.5f,0.5f,-0.5f, -1f,0f,0f),
            // Top (+Y)
            floatArrayOf(-0.5f,0.5f,0.5f, 0f,1f,0f,  0.5f,0.5f,0.5f, 0f,1f,0f,  0.5f,0.5f,-0.5f, 0f,1f,0f,
                         -0.5f,0.5f,0.5f, 0f,1f,0f,  0.5f,0.5f,-0.5f, 0f,1f,0f, -0.5f,0.5f,-0.5f, 0f,1f,0f),
            // Bottom (-Y)
            floatArrayOf(-0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f,0.5f, 0f,-1f,0f,
                         -0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f,0.5f, 0f,-1f,0f, -0.5f,-0.5f,0.5f, 0f,-1f,0f)
        )
        val out = FloatArray(36 * FLOATS_PER_VERTEX)
        var k = 0
        for (face in faces) {
            var v = 0
            while (v < face.size) {
                out[k++] = face[v++]
                out[k++] = face[v++]
                out[k++] = face[v++]
                out[k++] = face[v++]
                out[k++] = face[v++]
                out[k++] = face[v++]
                out[k++] = 1f
                out[k++] = 1f
                out[k++] = 1f
            }
        }
        return toFloatBuffer(out)
    }

    fun buildCone(segments: Int = 10): MeshData {
        val list = ArrayList<Float>(segments * 6 * FLOATS_PER_VERTEX)
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val x0 = cos(a0) * 0.5f
            val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f
            val z1 = sin(a1) * 0.5f
            val nx = cos(a0 + step * 0.5f)
            val nz = sin(a0 + step * 0.5f)
            // Side tri
            addVert(list, 0f, 0.5f, 0f, nx, 0.5f, nz)
            addVert(list, x0, -0.5f, z0, nx, 0.5f, nz)
            addVert(list, x1, -0.5f, z1, nx, 0.5f, nz)
            // Base cap
            addVert(list, 0f, -0.5f, 0f, 0f, -1f, 0f)
            addVert(list, x1, -0.5f, z1, 0f, -1f, 0f)
            addVert(list, x0, -0.5f, z0, 0f, -1f, 0f)
        }
        return toFloatBuffer(list.toFloatArray())
    }

    fun buildCylinder(segments: Int = 10): MeshData {
        val list = ArrayList<Float>(segments * 12 * FLOATS_PER_VERTEX)
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val x0 = cos(a0) * 0.5f
            val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f
            val z1 = sin(a1) * 0.5f
            val nx0 = cos(a0)
            val nz0 = sin(a0)
            val nx1 = cos(a1)
            val nz1 = sin(a1)

            addVert(list, x0, -0.5f, z0, nx0, 0f, nz0)
            addVert(list, x1, -0.5f, z1, nx1, 0f, nz1)
            addVert(list, x1, 0.5f, z1, nx1, 0f, nz1)

            addVert(list, x0, -0.5f, z0, nx0, 0f, nz0)
            addVert(list, x1, 0.5f, z1, nx1, 0f, nz1)
            addVert(list, x0, 0.5f, z0, nx0, 0f, nz0)

            // Top cap
            addVert(list, 0f, 0.5f, 0f, 0f, 1f, 0f)
            addVert(list, x0, 0.5f, z0, 0f, 1f, 0f)
            addVert(list, x1, 0.5f, z1, 0f, 1f, 0f)
        }
        return toFloatBuffer(list.toFloatArray())
    }

    fun buildIslandTerrain(sim: WorldSimulation, islandId: String): MeshData {
        val grid = 52
        val half = 48f
        val cell = (half * 2f) / grid
        val island = WorldCatalog.islandById(islandId)

        val heights = Array(grid + 1) { FloatArray(grid + 1) }
        for (gz in 0..grid) {
            val z = -half + gz * cell
            for (gx in 0..grid) {
                val x = -half + gx * cell
                heights[gz][gx] = sim.terrainHeight(islandId, x, z)
            }
        }

        val list = ArrayList<Float>(grid * grid * 6 * FLOATS_PER_VERTEX)
        for (gz in 0 until grid) {
            for (gx in 0 until grid) {
                val x0 = -half + gx * cell
                val z0 = -half + gz * cell
                val x1 = x0 + cell
                val z1 = z0 + cell

                val h00 = heights[gz][gx]
                val h10 = heights[gz][gx + 1]
                val h01 = heights[gz + 1][gx]
                val h11 = heights[gz + 1][gx + 1]

                emitTerrainVertex(list, x0, h00, z0, island, sim, islandId, cell)
                emitTerrainVertex(list, x0, h01, z1, island, sim, islandId, cell)
                emitTerrainVertex(list, x1, h11, z1, island, sim, islandId, cell)

                emitTerrainVertex(list, x0, h00, z0, island, sim, islandId, cell)
                emitTerrainVertex(list, x1, h11, z1, island, sim, islandId, cell)
                emitTerrainVertex(list, x1, h10, z0, island, sim, islandId, cell)
            }
        }
        return toFloatBuffer(list.toFloatArray())
    }

    fun buildOceanPlane(): MeshData {
        val grid = 32
        val half = 120f
        val cell = (half * 2f) / grid
        val list = ArrayList<Float>(grid * grid * 6 * FLOATS_PER_VERTEX)
        for (gz in 0 until grid) {
            for (gx in 0 until grid) {
                val x0 = -half + gx * cell
                val z0 = -half + gz * cell
                val x1 = x0 + cell
                val z1 = z0 + cell

                addVert(list, x0, 0f, z0, 0f, 1f, 0f)
                addVert(list, x0, 0f, z1, 0f, 1f, 0f)
                addVert(list, x1, 0f, z1, 0f, 1f, 0f)

                addVert(list, x0, 0f, z0, 0f, 1f, 0f)
                addVert(list, x1, 0f, z1, 0f, 1f, 0f)
                addVert(list, x1, 0f, z0, 0f, 1f, 0f)
            }
        }
        return toFloatBuffer(list.toFloatArray())
    }

    private fun emitTerrainVertex(
        list: MutableList<Float>,
        x: Float,
        y: Float,
        z: Float,
        island: com.example.model.IslandDef,
        sim: WorldSimulation,
        islandId: String,
        step: Float
    ) {
        val hL = sim.terrainHeight(islandId, x - step, z)
        val hR = sim.terrainHeight(islandId, x + step, z)
        val hD = sim.terrainHeight(islandId, x, z - step)
        val hU = sim.terrainHeight(islandId, x, z + step)
        var nx = hL - hR
        var ny = 2f * step
        var nz = hD - hU
        val len = max(0.001f, hypot(hypot(nx, ny), nz))
        nx /= len
        ny /= len
        nz /= len

        val (r, g, b) = when {
            y < -0.2f -> Triple(0.24f, 0.34f, 0.32f) // Underwater sand
            y < 0.75f -> Triple(0.84f, 0.77f, 0.56f) // Sandy beach
            island.biome == BiomeType.VOLCANIC_CALDERA && hypot(x, z) < 7.5f -> Triple(0.95f, 0.34f, 0.08f) // Lava crater
            y > 3.5f -> island.peakRgb
            else -> {
                val blend = ((y - 0.75f) / 2.8f).coerceIn(0f, 1f)
                Triple(
                    0.84f * (1f - blend) + island.groundRgb.first * blend,
                    0.77f * (1f - blend) + island.groundRgb.second * blend,
                    0.56f * (1f - blend) + island.groundRgb.third * blend
                )
            }
        }
        list.add(x); list.add(y); list.add(z)
        list.add(nx); list.add(ny); list.add(nz)
        list.add(r); list.add(g); list.add(b)
    }

    private fun addVert(
        list: MutableList<Float>,
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        list.add(x); list.add(y); list.add(z)
        list.add(nx); list.add(ny); list.add(nz)
        list.add(1f); list.add(1f); list.add(1f)
    }
}
