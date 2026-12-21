package com.example.game.render

import android.opengl.GLES30
import com.example.game.sim.TerrainMap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
    val vao: Int,
    val vbo: Int,
    val ibo: Int,
    val indexCount: Int
) {
    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

object MeshBuilder {
    // Vertex layout: pos(3), normal(3), uv(2), color(3) = 11 floats
    private const val STRIDE_BYTES = 11 * 4

    fun upload(vertices: FloatArray, indices: IntArray): GlMesh {
        val vaoArr = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(2, bufs, 0)
        GLES30.glBindVertexArray(vaoArr[0])

        val vb: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(vertices)
        vb.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        val ib: IntBuffer = ByteBuffer.allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder()).asIntBuffer().put(indices)
        ib.position(0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, ib, GLES30.GL_STATIC_DRAW)

        // loc 0: position
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0)
        // loc 1: normal
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 3 * 4)
        // loc 2: uv
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, STRIDE_BYTES, 6 * 4)
        // loc 3: color
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 8 * 4)

        GLES30.glBindVertexArray(0)
        return GlMesh(vaoArr[0], bufs[0], bufs[1], indices.size)
    }

    fun buildTerrain(terrain: TerrainMap): GlMesh {
        val c = terrain.campaign
        val res = terrain.gridRes
        val vertCount = (res + 1) * (res + 1)
        val verts = FloatArray(vertCount * 11)
        val indices = IntArray(res * res * 6)

        var p = 0
        for (gz in 0..res) {
            val z = -terrain.halfSize + gz * terrain.cellSize
            for (gx in 0..res) {
                val x = -terrain.halfSize + gx * terrain.cellSize
                val y = terrain.heightGrid(gx, gz)
                val (nx, ny, nz) = terrain.normalAt(x, z)
                val road = terrain.roadGrid(gx, gz)
                val bridge = terrain.bridgeGrid(gx, gz)
                val slope = 1f - ny.coerceIn(0f, 1f)

                var r: Float
                var g: Float
                var b: Float
                when {
                    bridge -> {
                        r = 0.44f; g = 0.41f; b = 0.35f
                    }
                    y < c.waterLevel + 0.16f -> {
                        r = c.dirtColorR * 0.72f; g = c.dirtColorG * 0.70f; b = c.dirtColorB * 0.65f
                    }
                    slope > 0.24f -> {
                        r = c.rockColorR; g = c.rockColorG; b = c.rockColorB
                    }
                    else -> {
                        val elevT = ((y - 0.5f) / 3.2f).coerceIn(0f, 1f)
                        r = c.grassColorR * (0.88f + elevT * 0.22f)
                        g = c.grassColorG * (0.90f + elevT * 0.18f)
                        b = c.grassColorB * (0.88f + elevT * 0.14f)
                    }
                }

                // Dirt supply road blend
                if (road > 0.01f && !bridge) {
                    val rw = road.coerceIn(0f, 1f) * 0.85f
                    r = r * (1f - rw) + c.dirtColorR * rw
                    g = g * (1f - rw) + c.dirtColorG * rw
                    b = b * (1f - rw) + c.dirtColorB * rw
                }

                // Subtle contour ridge lines for tactical high-ground readability
                val contour = abs((y * 1.15f) - Math.round(y * 1.15f))
                if (contour < 0.055f && y > c.waterLevel + 0.3f && !bridge) {
                    r *= 0.88f; g *= 0.88f; b *= 0.86f
                }

                // Slight golden tint on strategic high-ground plateaus
                if (y >= c.highGroundThreshold && !bridge) {
                    r = (r + 0.05f).coerceAtMost(1f)
                    g = (g + 0.05f).coerceAtMost(1f)
                }

                verts[p++] = x
                verts[p++] = y
                verts[p++] = z
                verts[p++] = nx
                verts[p++] = ny
                verts[p++] = nz
                verts[p++] = (x + terrain.halfSize) * 0.22f
                verts[p++] = (z + terrain.halfSize) * 0.22f
                verts[p++] = r
                verts[p++] = g
                verts[p++] = b
            }
        }

        var idx = 0
        for (gz in 0 until res) {
            for (gx in 0 until res) {
                val i0 = gz * (res + 1) + gx
                val i1 = i0 + 1
                val i2 = i0 + (res + 1)
                val i3 = i2 + 1
                indices[idx++] = i0; indices[idx++] = i2; indices[idx++] = i1
                indices[idx++] = i1; indices[idx++] = i2; indices[idx++] = i3
            }
        }
        return upload(verts, indices)
    }

    fun buildBox(
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ): GlMesh {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val faces = arrayOf(
            // normal, 4 corners
            floatArrayOf(0f, 0f, 1f, -hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz),
            floatArrayOf(0f, 0f, -1f, hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz),
            floatArrayOf(1f, 0f, 0f, hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz),
            floatArrayOf(-1f, 0f, 0f, -hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz),
            floatArrayOf(0f, 1f, 0f, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz),
            floatArrayOf(0f, -1f, 0f, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz)
        )
        val verts = FloatArray(faces.size * 4 * 11)
        val indices = IntArray(faces.size * 6)
        val uvs = arrayOf(0f to 1f, 1f to 1f, 1f to 0f, 0f to 0f)
        var vp = 0
        var ip = 0
        faces.forEachIndexed { fi, f ->
            val base = fi * 4
            for (ci in 0 until 4) {
                verts[vp++] = f[3 + ci * 3]
                verts[vp++] = f[4 + ci * 3]
                verts[vp++] = f[5 + ci * 3]
                verts[vp++] = f[0]; verts[vp++] = f[1]; verts[vp++] = f[2]
                verts[vp++] = uvs[ci].first; verts[vp++] = uvs[ci].second
                verts[vp++] = r; verts[vp++] = g; verts[vp++] = b
            }
            indices[ip++] = base; indices[ip++] = base + 1; indices[ip++] = base + 2
            indices[ip++] = base; indices[ip++] = base + 2; indices[ip++] = base + 3
        }
        return upload(verts, indices)
    }

    fun buildFlatQuad(): GlMesh {
        val verts = floatArrayOf(
            -0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
            0.5f, 0f, -0.5f, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f,
            0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
            -0.5f, 0f, 0.5f, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f
        )
        val indices = intArrayOf(0, 2, 1, 0, 3, 2)
        return upload(verts, indices)
    }

    fun buildCylinder(radius: Float = 0.5f, height: Float = 1f, segs: Int = 12): GlMesh {
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()
        val hy = height * 0.5f

        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * PI.toFloat() * 2f
            val cx = cos(a); val cz = sin(a)
            val u = i.toFloat() / segs
            // bottom ring
            verts.addAll(listOf(cx * radius, -hy, cz * radius, cx, 0f, cz, u, 1f, 1f, 1f, 1f))
            // top ring
            verts.addAll(listOf(cx * radius, hy, cz * radius, cx, 0f, cz, u, 0f, 1f, 1f, 1f))
        }
        for (i in 0 until segs) {
            val b0 = i * 2
            val t0 = b0 + 1
            val b1 = b0 + 2
            val t1 = b0 + 3
            indices.addAll(listOf(b0, b1, t0, t0, b1, t1))
        }
        // Top cap
        val topCenter = verts.size / 11
        verts.addAll(listOf(0f, hy, 0f, 0f, 1f, 0f, 0.5f, 0.5f, 1f, 1f, 1f))
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * PI.toFloat() * 2f
            verts.addAll(listOf(cos(a) * radius, hy, sin(a) * radius, 0f, 1f, 0f, 0.5f, 0.5f, 1f, 1f, 1f))
        }
        for (i in 0 until segs) {
            indices.addAll(listOf(topCenter, topCenter + i + 2, topCenter + i + 1))
        }
        return upload(verts.toFloatArray(), indices.toIntArray())
    }

    fun buildCone(radius: Float = 0.5f, height: Float = 1f, segs: Int = 10): GlMesh {
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()
        // apex
        verts.addAll(listOf(0f, height, 0f, 0f, 1f, 0f, 0.5f, 0f, 1f, 1f, 1f))
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * PI.toFloat() * 2f
            val cx = cos(a); val cz = sin(a)
            verts.addAll(listOf(cx * radius, 0f, cz * radius, cx * 0.8f, 0.6f, cz * 0.8f, i.toFloat() / segs, 1f, 1f, 1f, 1f))
        }
        for (i in 0 until segs) {
            indices.addAll(listOf(0, i + 2, i + 1))
        }
        return upload(verts.toFloatArray(), indices.toIntArray())
    }
}
