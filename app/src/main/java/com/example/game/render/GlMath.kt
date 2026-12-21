package com.example.game.render

import android.opengl.Matrix
import com.example.game.sim.TerrainMap
import kotlin.math.cos
import kotlin.math.sin

object GlMath {
    fun buildViewMatrix(
        out: FloatArray,
        targetX: Float,
        targetY: Float,
        targetZ: Float,
        distance: Float,
        yaw: Float,
        pitch: Float
    ) {
        val eyeX = targetX + cos(yaw) * cos(pitch) * distance
        val eyeY = targetY + sin(pitch) * distance
        val eyeZ = targetZ + sin(yaw) * cos(pitch) * distance
        Matrix.setLookAtM(out, 0, eyeX, eyeY, eyeZ, targetX, targetY, targetZ, 0f, 1f, 0f)
    }

    fun projectToScreen(
        vpMatrix: FloatArray,
        wx: Float,
        wy: Float,
        wz: Float,
        viewportW: Int,
        viewportH: Int,
        scratchIn: FloatArray,
        scratchOut: FloatArray
    ): Pair<Float, Float>? {
        scratchIn[0] = wx
        scratchIn[1] = wy
        scratchIn[2] = wz
        scratchIn[3] = 1f
        Matrix.multiplyMV(scratchOut, 0, vpMatrix, 0, scratchIn, 0)
        val w = scratchOut[3]
        if (w <= 0.001f) return null
        val ndcX = scratchOut[0] / w
        val ndcY = scratchOut[1] / w
        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        return Pair(sx, sy)
    }

    fun raycastTerrain(
        invVp: FloatArray,
        screenX: Float,
        screenY: Float,
        viewportW: Int,
        viewportH: Int,
        terrain: TerrainMap
    ): Pair<Float, Float>? {
        if (viewportW <= 0 || viewportH <= 0) return null
        val ndcX = (screenX / viewportW) * 2f - 1f
        val ndcY = 1f - (screenY / viewportH) * 2f

        val near = floatArrayOf(ndcX, ndcY, -1f, 1f)
        val far = floatArrayOf(ndcX, ndcY, 1f, 1f)
        val nearW = FloatArray(4)
        val farW = FloatArray(4)
        Matrix.multiplyMV(nearW, 0, invVp, 0, near, 0)
        Matrix.multiplyMV(farW, 0, invVp, 0, far, 0)
        if (nearW[3] == 0f || farW[3] == 0f) return null

        val ox = nearW[0] / nearW[3]
        val oy = nearW[1] / nearW[3]
        val oz = nearW[2] / nearW[3]
        val fx = farW[0] / farW[3]
        val fy = farW[1] / farW[3]
        val fz = farW[2] / farW[3]
        val dx = fx - ox
        val dy = fy - oy
        val dz = fz - oz

        // Coarse-to-fine march against elevated heightmap
        var prevT = 0f
        var prevDiff = oy - terrain.heightAt(ox, oz)
        val steps = 80
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val px = ox + dx * t
            val py = oy + dy * t
            val pz = oz + dz * t
            val diff = py - terrain.heightAt(px, pz)
            if (diff <= 0f && prevDiff >= 0f) {
                var a = prevT
                var b = t
                repeat(6) {
                    val m = (a + b) * 0.5f
                    val mx = ox + dx * m
                    val my = oy + dy * m
                    val mz = oz + dz * m
                    if (my - terrain.heightAt(mx, mz) > 0f) a = m else b = m
                }
                val finalT = (a + b) * 0.5f
                val hx = (ox + dx * finalT).coerceIn(-terrain.halfSize + 1f, terrain.halfSize - 1f)
                val hz = (oz + dz * finalT).coerceIn(-terrain.halfSize + 1f, terrain.halfSize - 1f)
                return Pair(hx, hz)
            }
            prevT = t
            prevDiff = diff
        }

        // Fallback ground plane y = 1.0
        if (kotlin.math.abs(dy) > 0.0001f) {
            val t = (1.0f - oy) / dy
            if (t in 0f..1f) {
                val hx = (ox + dx * t).coerceIn(-terrain.halfSize + 1f, terrain.halfSize - 1f)
                val hz = (oz + dz * t).coerceIn(-terrain.halfSize + 1f, terrain.halfSize - 1f)
                return Pair(hx, hz)
            }
        }
        return null
    }
}
