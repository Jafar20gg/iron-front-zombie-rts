package com.example.game.render

import android.opengl.GLES30
import com.example.game.data.GrassInstance
import com.example.game.sim.TerrainMap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class InstancedGrassBatch(
    val vao: Int,
    private val baseVbo: Int,
    private val baseIbo: Int,
    private val instVbo: Int,
    private val indexCount: Int,
    val instanceCount: Int
) {
    fun draw() {
        if (instanceCount <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0, instanceCount)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(3, intArrayOf(baseVbo, baseIbo, instVbo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

object GeometryFactory {

    // Vertex layout matches MeshBuilder: pos(3), normal(3), uv(2), color(3) = 11 floats
    private fun appendVert(list: MutableList<Float>, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
        list.add(x); list.add(y); list.add(z)
        list.add(nx); list.add(ny); list.add(nz)
        list.add(u); list.add(v)
        list.add(r); list.add(g); list.add(b)
    }

    private fun pushQuad(
        verts: MutableList<Float>,
        indices: MutableList<Int>,
        p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray,
        u0: Float = 0f, v0: Float = 1f, u1: Float = 1f, v1: Float = 0f
    ) {
        val ax = p1[0] - p0[0]; val ay = p1[1] - p0[1]; val az = p1[2] - p0[2]
        val bx = p3[0] - p0[0]; val by = p3[1] - p0[1]; val bz = p3[2] - p0[2]
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        val base = verts.size / 11
        appendVert(verts, p0[0], p0[1], p0[2], nx, ny, nz, u0, v0)
        appendVert(verts, p1[0], p1[1], p1[2], nx, ny, nz, u1, v0)
        appendVert(verts, p2[0], p2[1], p2[2], nx, ny, nz, u1, v1)
        appendVert(verts, p3[0], p3[1], p3[2], nx, ny, nz, u0, v1)
        indices.add(base); indices.add(base + 1); indices.add(base + 2)
        indices.add(base); indices.add(base + 2); indices.add(base + 3)
    }

    // Subdivided water grid encoding depth (0 = shore, 1 = deep center) into aCol.r
    fun buildWaterGrid(terrain: TerrainMap, res: Int = 48): GlMesh {
        val c = terrain.campaign
        val half = terrain.halfSize
        val cell = (half * 2f) / res
        val verts = FloatArray((res + 1) * (res + 1) * 11)
        val indices = IntArray(res * res * 6)
        var p = 0
        for (gz in 0..res) {
            val z = -half + gz * cell
            for (gx in 0..res) {
                val x = -half + gx * cell
                val bedY = terrain.heightAt(x, z)
                val depth = ((c.waterLevel - bedY) / 1.45f).coerceIn(0f, 1f)
                verts[p++] = x
                verts[p++] = c.waterLevel
                verts[p++] = z
                verts[p++] = 0f; verts[p++] = 1f; verts[p++] = 0f
                verts[p++] = gx.toFloat() / res
                verts[p++] = gz.toFloat() / res
                verts[p++] = depth; verts[p++] = 0f; verts[p++] = 0f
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
        return MeshBuilder.upload(verts, indices)
    }

    // Beveled / sloped WWII armored tank hull (unit size ~1x1x1 centered at origin)
    fun buildSlopedHull(): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val bl = 0.50f; val br = -0.50f; val bw = 0.50f; val by = -0.35f
        val tl = 0.36f; val tr = -0.44f; val tw = 0.44f; val ty = 0.38f

        val p0 = floatArrayOf(bl, by, -bw); val p1 = floatArrayOf(bl, by, bw)
        val p2 = floatArrayOf(br, by, bw);  val p3 = floatArrayOf(br, by, -bw)
        val t0 = floatArrayOf(tl, ty, -tw); val t1 = floatArrayOf(tl, ty, tw)
        val t2 = floatArrayOf(tr, ty, tw);  val t3 = floatArrayOf(tr, ty, -tw)
        // Lower glacis nose lip
        val n0 = floatArrayOf(0.56f, 0.02f, -bw * 0.96f)
        val n1 = floatArrayOf(0.56f, 0.02f, bw * 0.96f)

        // Top deck
        pushQuad(v, idx, t1, t0, t3, t2)
        // Bottom belly
        pushQuad(v, idx, p0, p1, p2, p3)
        // Sloped front upper glacis
        pushQuad(v, idx, n1, n0, t0, t1)
        // Lower front glacis
        pushQuad(v, idx, p1, p0, n0, n1)
        // Rear engine plate
        pushQuad(v, idx, p3, p2, t2, t3)
        // Left sloped flank
        pushQuad(v, idx, p2, p1, t1, t2)
        // Right sloped flank
        pushQuad(v, idx, p0, p3, t3, t0)
        // Side nose wedges (proper non-degenerate triangles with outward normals)
        run {
            val base = v.size / 11
            appendVert(v, p1[0], p1[1], p1[2], 0f, 0f, 1f, 0f, 1f)
            appendVert(v, n1[0], n1[1], n1[2], 0f, 0f, 1f, 1f, 0.5f)
            appendVert(v, t1[0], t1[1], t1[2], 0f, 0f, 1f, 0.5f, 0f)
            idx.add(base); idx.add(base + 1); idx.add(base + 2)
        }
        run {
            val base = v.size / 11
            appendVert(v, n0[0], n0[1], n0[2], 0f, 0f, -1f, 1f, 0.5f)
            appendVert(v, p0[0], p0[1], p0[2], 0f, 0f, -1f, 0f, 1f)
            appendVert(v, t0[0], t0[1], t0[2], 0f, 0f, -1f, 0.5f, 0f)
            idx.add(base); idx.add(base + 1); idx.add(base + 2)
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Beveled / cast WWII turret with angled front mantlet cheeks
    fun buildSlopedTurret(): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val segs = 8
        val botR = 0.56f
        val topR = 0.44f
        val hy = 0.36f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat() + 0.392f
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat() + 0.392f
            val stretchX0 = if (cos(a0) > 0f) 1.24f else 1.10f
            val stretchX1 = if (cos(a1) > 0f) 1.24f else 1.10f
            val p0 = floatArrayOf(cos(a0) * botR * stretchX0, -hy, sin(a0) * botR)
            val p1 = floatArrayOf(cos(a1) * botR * stretchX1, -hy, sin(a1) * botR)
            val t1 = floatArrayOf(cos(a1) * topR * stretchX1 * 0.96f, hy, sin(a1) * topR)
            val t0 = floatArrayOf(cos(a0) * topR * stretchX0 * 0.96f, hy, sin(a0) * topR)
            pushQuad(v, idx, p0, p1, t1, t0, 0f, 1f, 0.5f, 0f)
        }
        // Top turret roof cap
        val topCenter = v.size / 11
        appendVert(v, 0f, hy, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * 2f * PI.toFloat() + 0.392f
            val stretchX = if (cos(a) > 0f) 1.24f else 1.10f
            appendVert(v, cos(a) * topR * stretchX * 0.96f, hy, sin(a) * topR, 0f, 1f, 0f, cos(a) * 0.5f + 0.5f, sin(a) * 0.5f + 0.5f)
        }
        for (i in 0 until segs) {
            idx.add(topCenter); idx.add(topCenter + i + 2); idx.add(topCenter + i + 1)
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Pillowy rounded individual burlap sandbag
    fun buildSandbagMesh(): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val lat = 5
        val lon = 10
        for (i in 0..lat) {
            val th = (i.toFloat() / lat) * PI.toFloat()
            val sinT = sin(th); val cosT = cos(th)
            for (j in 0..lon) {
                val ph = (j.toFloat() / lon) * 2f * PI.toFloat()
                val sx = cos(ph) * sinT
                val sy = cosT
                val sz = sin(ph) * sinT
                // Slightly squashed pillow shape
                val px = sx * 0.52f
                val py = sy * 0.22f
                val pz = sz * 0.30f
                val len = sqrt(sx * sx + sy * sy * 3f + sz * sz).coerceAtLeast(1e-4f)
                appendVert(v, px, py, pz, sx / len, (sy * 1.7f) / len, sz / len, j.toFloat() / lon, i.toFloat() / lat)
            }
        }
        for (i in 0 until lat) {
            for (j in 0 until lon) {
                val a = i * (lon + 1) + j
                val b = a + lon + 1
                idx.add(a); idx.add(b); idx.add(a + 1)
                idx.add(a + 1); idx.add(b); idx.add(b + 1)
            }
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Irregular faceted boulder / rubble chunk
    fun buildBoulderMesh(seed: Int = 7): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val lat = 5
        val lon = 7
        val ring = Array(lat + 1) { Array(lon + 1) { FloatArray(3) } }
        for (i in 0..lat) {
            val th = (i.toFloat() / lat) * PI.toFloat()
            for (j in 0..lon) {
                val ph = ((j % lon).toFloat() / lon) * 2f * PI.toFloat()
                val disp = 0.72f + 0.34f * abs(sin(th * 2.7f + ph * 1.9f + seed)) +
                    0.16f * cos(ph * 3.1f - th * 2.2f)
                ring[i][j] = floatArrayOf(
                    cos(ph) * sin(th) * disp,
                    (cos(th) * 0.72f + 0.12f) * disp,
                    sin(ph) * sin(th) * disp * 0.85f
                )
            }
        }
        for (i in 0 until lat) {
            for (j in 0 until lon) {
                pushQuad(
                    v, idx,
                    ring[i][j], ring[i + 1][j], ring[i + 1][j + 1], ring[i][j + 1],
                    j.toFloat() / lon, i.toFloat() / lat,
                    (j + 1).toFloat() / lon, (i + 1).toFloat() / lat
                )
            }
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Drooped radial pine bough umbrella tier (for alpha-cutout branch texture!)
    fun buildPineTierMesh(): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val segs = 10
        val centerIdx = 0
        appendVert(v, 0f, 0.42f, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            val wobble = 0.86f + 0.22f * sin(a * 5f)
            val rx = cos(a) * wobble
            val rz = sin(a) * wobble
            appendVert(v, rx, -0.14f, rz, cos(a) * 0.45f, 0.89f, sin(a) * 0.45f, cos(a) * 0.48f + 0.5f, sin(a) * 0.48f + 0.5f)
        }
        for (i in 0 until segs) {
            idx.add(centerIdx); idx.add(i + 2); idx.add(i + 1)
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // 3 intersecting angled foliage cards for volumetric oak canopy / bushes / grass tufts
    fun buildCrossCardMesh(isFlatCluster: Boolean = false): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val count = 3
        for (k in 0 until count) {
            val ang = (k.toFloat() / count) * PI.toFloat()
            val c = cos(ang) * 0.55f
            val s = sin(ang) * 0.55f
            val yBot = if (isFlatCluster) -0.45f else 0.0f
            val yTop = if (isFlatCluster) 0.55f else 1.0f
            val p0 = floatArrayOf(-c, yBot, -s)
            val p1 = floatArrayOf(c, yBot, s)
            val p2 = floatArrayOf(c, yTop, s)
            val p3 = floatArrayOf(-c, yTop, -s)
            val base = v.size / 11
            val nx = -sin(ang)
            val nz = cos(ang)
            appendVert(v, p0[0], p0[1], p0[2], nx, 0.45f, nz, 0f, 1f)
            appendVert(v, p1[0], p1[1], p1[2], nx, 0.45f, nz, 1f, 1f)
            appendVert(v, p2[0], p2[1], p2[2], nx, 0.45f, nz, 1f, 0f)
            appendVert(v, p3[0], p3[1], p3[2], nx, 0.45f, nz, 0f, 0f)
            idx.add(base); idx.add(base + 1); idx.add(base + 2)
            idx.add(base); idx.add(base + 2); idx.add(base + 3)
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Streamlined ribbed airship/blimp hull envelope (elongated along X)
    fun buildBlimpHullMesh(): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val slices = 16
        val stacks = 14
        for (i in 0..stacks) {
            val u = i.toFloat() / stacks
            val th = u * PI.toFloat()
            val x = -cos(th) * 3.6f
            // Teardrop taper slightly narrower at tail (-X)
            val taper = if (x < 0f) 0.88f + 0.12f * (1f + x / 3.6f) else 1.0f
            val baseR = sin(th) * 1.18f * taper
            for (j in 0..slices) {
                val fv = j.toFloat() / slices
                val ph = fv * 2f * PI.toFloat()
                // 12 longitudinal structural rib ridges
                val rib = 1f + 0.045f * sin(ph * 12f)
                val r = baseR * rib
                val y = cos(ph) * r
                val z = sin(ph) * r
                val nx = -cos(th) * 0.45f
                val ny = cos(ph) * sin(th)
                val nz = sin(ph) * sin(th)
                val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                appendVert(v, x, y, z, nx / nl, ny / nl, nz / nl, u * 2f, fv)
            }
        }
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = i * (slices + 1) + j
                val b = a + slices + 1
                idx.add(a); idx.add(b); idx.add(a + 1)
                idx.add(a + 1); idx.add(b); idx.add(b + 1)
            }
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Open-ended volumetric beam cone (apex at y=0, flares to y=-1 radius=1)
    fun buildVolumetricConeMesh(segs: Int = 18): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            val cx = cos(a); val cz = sin(a)
            appendVert(v, cx * 0.06f, 0f, cz * 0.06f, cx, 0.25f, cz, i.toFloat() / segs, 0f)
            appendVert(v, cx * 1.0f, -1f, cz * 1.0f, cx, 0.25f, cz, i.toFloat() / segs, 1f)
        }
        for (i in 0 until segs) {
            val b0 = i * 2
            idx.add(b0); idx.add(b0 + 1); idx.add(b0 + 2)
            idx.add(b0 + 2); idx.add(b0 + 1); idx.add(b0 + 3)
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Vertical billboard quad for fire, smoke, sparks (centered at origin, Y up)
    fun buildVerticalQuad(): GlMesh {
        val verts = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 1f, 1f,
            0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f,
            0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f,
            -0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f
        )
        return MeshBuilder.upload(verts, intArrayOf(0, 1, 2, 0, 2, 3))
    }

    // Barbed wire coil torus helix strip
    fun buildBarbedCoilMesh(): GlMesh {
        val v = mutableListOf<Float>()
        val idx = mutableListOf<Int>()
        val turns = 5
        val steps = 40
        val thick = 0.032f
        for (i in 0 until steps) {
            val t = i.toFloat() / (steps - 1)
            val ang = t * turns * 2f * PI.toFloat()
            val cx = (t - 0.5f) * 2.2f
            val cy = cos(ang) * 0.24f + 0.28f
            val cz = sin(ang) * 0.24f
            val nextT = (i + 1).toFloat() / (steps - 1)
            val nAng = nextT * turns * 2f * PI.toFloat()
            val nxPos = (nextT - 0.5f) * 2.2f
            val nyPos = cos(nAng) * 0.24f + 0.28f
            val nzPos = sin(nAng) * 0.24f
            pushQuad(
                v, idx,
                floatArrayOf(cx, cy - thick, cz),
                floatArrayOf(nxPos, nyPos - thick, nzPos),
                floatArrayOf(nxPos, nyPos + thick, nzPos),
                floatArrayOf(cx, cy + thick, cz)
            )
        }
        return MeshBuilder.upload(v.toFloatArray(), idx.toIntArray())
    }

    // Build hardware-instanced batch for swaying grass tufts / ferns / bushes
    fun buildInstancedGrassBatch(instances: List<GrassInstance>, isFlatCluster: Boolean): InstancedGrassBatch {
        val baseVerts = mutableListOf<Float>()
        val baseIdx = mutableListOf<Int>()
        val count = 3
        for (k in 0 until count) {
            val ang = (k.toFloat() / count) * PI.toFloat()
            val c = cos(ang) * 0.55f
            val s = sin(ang) * 0.55f
            val yBot = if (isFlatCluster) -0.15f else 0.0f
            val yTop = if (isFlatCluster) 0.90f else 1.0f
            val base = baseVerts.size / 5
            // pos(3) + uv(2)
            baseVerts.add(-c); baseVerts.add(yBot); baseVerts.add(-s); baseVerts.add(0f); baseVerts.add(1f)
            baseVerts.add(c); baseVerts.add(yBot); baseVerts.add(s); baseVerts.add(1f); baseVerts.add(1f)
            baseVerts.add(c); baseVerts.add(yTop); baseVerts.add(s); baseVerts.add(1f); baseVerts.add(0f)
            baseVerts.add(-c); baseVerts.add(yTop); baseVerts.add(-s); baseVerts.add(0f); baseVerts.add(0f)
            baseIdx.add(base); baseIdx.add(base + 1); baseIdx.add(base + 2)
            baseIdx.add(base); baseIdx.add(base + 2); baseIdx.add(base + 3)
        }

        // Instance layout: pos(3)+scaleXZ(1), scaleY(1)+yaw(1)+phase(1)+pad(1), color(3) = 11 floats
        val instData = FloatArray(instances.size * 11)
        var p = 0
        for (g in instances) {
            instData[p++] = g.x
            instData[p++] = g.y - 0.04f
            instData[p++] = g.z
            instData[p++] = g.scaleX
            instData[p++] = g.scaleY
            instData[p++] = g.yaw
            instData[p++] = g.phase
            instData[p++] = 0f
            instData[p++] = g.r
            instData[p++] = g.g
            instData[p++] = g.b
        }

        val vaoArr = IntArray(1)
        val bufs = IntArray(3)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(3, bufs, 0)
        GLES30.glBindVertexArray(vaoArr[0])

        val vbArr = baseVerts.toFloatArray()
        val vb = ByteBuffer.allocateDirect(vbArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(vbArr)
        vb.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vbArr.size * 4, vb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 5 * 4, 0)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 5 * 4, 3 * 4)

        val ibArr = baseIdx.toIntArray()
        val ib = ByteBuffer.allocateDirect(ibArr.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer().put(ibArr)
        ib.position(0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibArr.size * 4, ib, GLES30.GL_STATIC_DRAW)

        val instBuf = ByteBuffer.allocateDirect(instData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(instData)
        instBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[2])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, instData.size * 4, instBuf, GLES30.GL_STATIC_DRAW)

        val stride = 11 * 4
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glVertexAttribDivisor(4, 1)

        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 4, GLES30.GL_FLOAT, false, stride, 4 * 4)
        GLES30.glVertexAttribDivisor(5, 1)

        GLES30.glEnableVertexAttribArray(6)
        GLES30.glVertexAttribPointer(6, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)
        GLES30.glVertexAttribDivisor(6, 1)

        GLES30.glBindVertexArray(0)
        return InstancedGrassBatch(vaoArr[0], bufs[0], bufs[1], bufs[2], ibArr.size, instances.size)
    }
}
