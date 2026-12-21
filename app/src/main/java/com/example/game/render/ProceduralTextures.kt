package com.example.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.game.data.GraphicsQuality
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class ProceduralTextures {
    // Terrain PBR maps (1024x1024 on High/Ultra, 512x512 on Medium)
    var terrainDetailTex = 0
    var terrainNormalTex = 0
    var terrainRoughnessTex = 0
    var rockTex = 0
    var rockNormalTex = 0

    // Armor, track & structure PBR maps
    var armorTex = 0
    var armorNormalTex = 0
    var armorRoughnessTex = 0
    var trackTex = 0
    var concreteTex = 0
    var concreteNormalTex = 0
    var sandbagTex = 0
    var sandbagNormalTex = 0
    var camoTex = 0
    var blimpFabricTex = 0
    var blimpFabricNormalTex = 0

    // Water & Vegetation
    var waterNormalTex = 0
    var pineBranchTex = 0
    var oakFoliageTex = 0
    var barkTex = 0
    var grassTuftTex = 0
    var fernTex = 0

    // Decals & VFX
    var softCircleTex = 0
    var shockwaveTex = 0
    var sparkTex = 0
    var craterTex = 0
    var emberTex = 0
    var treadTex = 0

    var currentTerrainSize = 0
        private set

    fun createTerrainStage(quality: GraphicsQuality) {
        deleteTerrainStage()
        val size = quality.terrainTexSize
        currentTerrainSize = size
        val (hField, alb, nrm, rough) = buildTerrainPbrSet(size)
        terrainDetailTex = uploadBitmap(alb, repeat = true)
        terrainNormalTex = uploadBitmap(nrm, repeat = true)
        terrainRoughnessTex = uploadBitmap(rough, repeat = true)
        // Rock set (512 on High/Ultra, 256 on Medium)
        val rockSize = quality.propTexSize
        val (rAlb, rNrm) = buildRockPbrSet(rockSize)
        rockTex = uploadBitmap(rAlb, repeat = true)
        rockNormalTex = uploadBitmap(rNrm, repeat = true)
        // Keep compiler happy about unused height field
        if (hField.isEmpty()) return
    }

    fun createStructureStage(quality: GraphicsQuality) {
        deleteStructureStage()
        val size = quality.propTexSize
        val (aAlb, aNrm, aRgh) = buildArmorPbrSet(size)
        armorTex = uploadBitmap(aAlb, repeat = true)
        armorNormalTex = uploadBitmap(aNrm, repeat = true)
        armorRoughnessTex = uploadBitmap(aRgh, repeat = true)

        trackTex = uploadBitmap(makeTrackBitmap(256), repeat = true)

        val (cAlb, cNrm) = buildConcretePbrSet(size)
        concreteTex = uploadBitmap(cAlb, repeat = true)
        concreteNormalTex = uploadBitmap(cNrm, repeat = true)

        val (sAlb, sNrm) = buildSandbagPbrSet(size)
        sandbagTex = uploadBitmap(sAlb, repeat = true)
        sandbagNormalTex = uploadBitmap(sNrm, repeat = true)

        camoTex = uploadBitmap(makeCamoBitmap(256), repeat = true)

        val (bAlb, bNrm) = buildBlimpFabricSet(256)
        blimpFabricTex = uploadBitmap(bAlb, repeat = true)
        blimpFabricNormalTex = uploadBitmap(bNrm, repeat = true)
    }

    fun createNatureAndVfxStage() {
        deleteNatureAndVfxStage()
        waterNormalTex = uploadBitmap(makeWaterNormalBitmap(256), repeat = true)
        pineBranchTex = uploadBitmap(makePineBranchBitmap(256), repeat = false)
        oakFoliageTex = uploadBitmap(makeOakFoliageBitmap(256), repeat = false)
        barkTex = uploadBitmap(makeBarkBitmap(256), repeat = true)
        grassTuftTex = uploadBitmap(makeGrassTuftBitmap(256), repeat = false)
        fernTex = uploadBitmap(makeFernBitmap(256), repeat = false)

        softCircleTex = uploadBitmap(makeSoftCircleBitmap(128), repeat = false)
        shockwaveTex = uploadBitmap(makeShockwaveBitmap(256), repeat = false)
        sparkTex = uploadBitmap(makeSparkBitmap(64), repeat = false)
        craterTex = uploadBitmap(makeCraterBitmap(256), repeat = false)
        emberTex = uploadBitmap(makeEmberBitmap(256), repeat = false)
        treadTex = uploadBitmap(makeTreadBitmap(128), repeat = false)
    }

    fun createAll(quality: GraphicsQuality = GraphicsQuality.HIGH) {
        createTerrainStage(quality)
        createStructureStage(quality)
        createNatureAndVfxStage()
    }

    private fun deleteTerrainStage() {
        val ids = intArrayOf(terrainDetailTex, terrainNormalTex, terrainRoughnessTex, rockTex, rockNormalTex)
        GLES30.glDeleteTextures(ids.size, ids, 0)
        terrainDetailTex = 0; terrainNormalTex = 0; terrainRoughnessTex = 0; rockTex = 0; rockNormalTex = 0
    }

    private fun deleteStructureStage() {
        val ids = intArrayOf(
            armorTex, armorNormalTex, armorRoughnessTex, trackTex,
            concreteTex, concreteNormalTex, sandbagTex, sandbagNormalTex,
            camoTex, blimpFabricTex, blimpFabricNormalTex
        )
        GLES30.glDeleteTextures(ids.size, ids, 0)
        armorTex = 0; armorNormalTex = 0; armorRoughnessTex = 0; trackTex = 0
        concreteTex = 0; concreteNormalTex = 0; sandbagTex = 0; sandbagNormalTex = 0
        camoTex = 0; blimpFabricTex = 0; blimpFabricNormalTex = 0
    }

    private fun deleteNatureAndVfxStage() {
        val ids = intArrayOf(
            waterNormalTex, pineBranchTex, oakFoliageTex, barkTex, grassTuftTex, fernTex,
            softCircleTex, shockwaveTex, sparkTex, craterTex, emberTex, treadTex
        )
        GLES30.glDeleteTextures(ids.size, ids, 0)
        waterNormalTex = 0; pineBranchTex = 0; oakFoliageTex = 0; barkTex = 0; grassTuftTex = 0; fernTex = 0
        softCircleTex = 0; shockwaveTex = 0; sparkTex = 0; craterTex = 0; emberTex = 0; treadTex = 0
    }

    fun deleteAll() {
        deleteTerrainStage()
        deleteStructureStage()
        deleteNatureAndVfxStage()
        currentTerrainSize = 0
    }

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean): Int {
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        return id[0]
    }

    // ---- Fast Tileable Value Noise Helpers ----

    private fun hash2i(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0x7fffffff) / 2147483647f
    }

    private fun tileNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val fx = u * period
        val fy = v * period
        val ix = kotlin.math.floor(fx).toInt()
        val iy = kotlin.math.floor(fy).toInt()
        val tx = fx - ix
        val ty = fy - iy
        val sx = tx * tx * (3f - 2f * tx)
        val sy = ty * ty * (3f - 2f * ty)
        val x0 = ((ix % period) + period) % period
        val y0 = ((iy % period) + period) % period
        val x1 = (x0 + 1) % period
        val y1 = (y0 + 1) % period
        val n00 = hash2i(x0, y0, seed)
        val n10 = hash2i(x1, y0, seed)
        val n01 = hash2i(x0, y1, seed)
        val n11 = hash2i(x1, y1, seed)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun fbmTile(u: Float, v: Float, basePeriod: Int, octaves: Int, seed: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = basePeriod
        var norm = 0f
        for (o in 0 until octaves) {
            sum += tileNoise(u, v, freq, seed + o * 97) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2
        }
        return sum / norm
    }

    private fun heightToNormalBitmap(h: FloatArray, size: Int, strength: Float): Bitmap {
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val ym = ((y - 1 + size) % size) * size
            val yp = ((y + 1) % size) * size
            val row = y * size
            for (x in 0 until size) {
                val xm = (x - 1 + size) % size
                val xp = (x + 1) % size
                val hl = h[row + xm]
                val hr = h[row + xp]
                val hu = h[ym + x]
                val hd = h[yp + x]
                val nx = (hl - hr) * strength
                val ny = (hu - hd) * strength
                val nz = 1f
                val invLen = 1f / sqrt(nx * nx + ny * ny + nz * nz)
                val r = ((nx * invLen * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val g = ((ny * invLen * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val b = ((nz * invLen * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                px[row + x] = Color.rgb(r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    // ---- 1. Terrain Multi-Layer PBR Set (1024x1024 on High/Ultra) ----
    private class TerrainSet(val h: FloatArray, val alb: Bitmap, val nrm: Bitmap, val rgh: Bitmap)

    private operator fun TerrainSet.component1() = h
    private operator fun TerrainSet.component2() = alb
    private operator fun TerrainSet.component3() = nrm
    private operator fun TerrainSet.component4() = rgh

    private fun buildTerrainPbrSet(size: Int): TerrainSet {
        val h = FloatArray(size * size)
        val albPx = IntArray(size * size)
        val rghPx = IntArray(size * size)
        val inv = 1f / size
        for (y in 0 until size) {
            val v = y * inv
            val row = y * size
            for (x in 0 until size) {
                val u = x * inv
                val macro = fbmTile(u, v, 8, 4, 1944)
                val micro = tileNoise(u, v, 48, 313)
                val grain = tileNoise(u, v, 96, 809)
                // Fine clod/pebble ridges
                val pebble = abs(tileNoise(u, v, 32, 555) - 0.5f) * 2f
                val height = macro * 0.55f + pebble * 0.22f + micro * 0.15f + grain * 0.08f
                h[row + x] = height

                // Subtle organic tint variation (multiplied by shader biome layers!)
                val shade = (0.74f + height * 0.42f + (grain - 0.5f) * 0.10f).coerceIn(0.62f, 1.15f)
                val warmShift = (macro - 0.45f) * 18f
                val r = (shade * 226f + warmShift).toInt().coerceIn(130, 255)
                val g = (shade * 228f + warmShift * 0.4f).toInt().coerceIn(130, 255)
                val b = (shade * 214f - warmShift * 0.35f).toInt().coerceIn(120, 255)
                albPx[row + x] = Color.rgb(r, g, b)

                // R = roughness, G = ambient occlusion, B = dampness mask
                val rough = (0.88f - macro * 0.22f + (1f - pebble) * 0.12f).coerceIn(0.42f, 0.98f)
                val ao = (0.68f + height * 0.34f).coerceIn(0.55f, 1.0f)
                val damp = ((0.52f - macro) * 2.2f).coerceIn(0f, 1f)
                rghPx[row + x] = Color.rgb((rough * 255f).toInt(), (ao * 255f).toInt(), (damp * 255f).toInt())
            }
        }
        val alb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        alb.setPixels(albPx, 0, size, 0, 0, size, size)
        val rgh = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        rgh.setPixels(rghPx, 0, size, 0, 0, size, size)
        val nrm = heightToNormalBitmap(h, size, if (size >= 1024) 7.5f else 5.2f)
        return TerrainSet(h, alb, nrm, rgh)
    }

    // ---- 2. Rock Cliff PBR Set (cracked stratified stone + moss crevices) ----
    private fun buildRockPbrSet(size: Int): Pair<Bitmap, Bitmap> {
        val h = FloatArray(size * size)
        val px = IntArray(size * size)
        val inv = 1f / size
        for (y in 0 until size) {
            val v = y * inv
            val row = y * size
            for (x in 0 until size) {
                val u = x * inv
                val strata = sin(v * 6.283f * 5f + fbmTile(u, v, 4, 3, 21) * 3.5f) * 0.5f + 0.5f
                val crackRaw = abs(fbmTile(u, v, 8, 4, 71) - 0.5f)
                val crack = if (crackRaw < 0.045f) crackRaw / 0.045f else 1f
                val micro = tileNoise(u, v, 40, 129)
                val hv = (strata * 0.48f + micro * 0.25f + 0.27f) * (0.35f + 0.65f * crack)
                h[row + x] = hv
                val moss = ((1f - crack) * 0.65f + (strata < 0.25f).let { if (it) 0.22f else 0f }).coerceIn(0f, 0.7f)
                val br = (122f + hv * 75f) * (1f - moss * 0.42f) + 64f * moss
                val bg = (118f + hv * 70f) * (1f - moss * 0.28f) + 88f * moss
                val bb = (108f + hv * 62f) * (1f - moss * 0.48f) + 46f * moss
                px[row + x] = Color.rgb(br.toInt().coerceIn(0, 255), bg.toInt().coerceIn(0, 255), bb.toInt().coerceIn(0, 255))
            }
        }
        val alb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        alb.setPixels(px, 0, size, 0, 0, size, size)
        return alb to heightToNormalBitmap(h, size, 8.5f)
    }

    // ---- 3. Armored Steel Plate PBR Set (rivets, seams, edge wear, grime) ----
    private fun buildArmorPbrSet(size: Int): Triple<Bitmap, Bitmap, Bitmap> {
        val h = FloatArray(size * size)
        val alb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(alb)
        c.drawColor(Color.rgb(218, 218, 214))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1945)

        // Subtle brushed steel grain & weathering streaks
        for (y in 0 until size step 2) {
            val v = 200 + rng.nextInt(36)
            p.color = Color.argb(65, v, v, v - 3)
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        }
        // Subtle vertical oil/dust drips
        for (i in 0 until 22) {
            val x = rng.nextFloat() * size
            val len = size * (0.15f + rng.nextFloat() * 0.45f)
            p.shader = LinearGradient(x, 0f, x, len, Color.argb(60, 72, 62, 48), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            p.strokeWidth = 2f + rng.nextFloat() * 6f
            c.drawLine(x, 0f, x, len, p)
        }
        p.shader = null

        // Welded panel seams + edge wear highlights
        p.color = Color.argb(140, 38, 40, 36)
        p.strokeWidth = (size * 0.012f).coerceAtLeast(2f)
        c.drawLine(0f, size * 0.5f, size.toFloat(), size * 0.5f, p)
        c.drawLine(size * 0.5f, 0f, size * 0.5f, size.toFloat(), p)
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)

        // Bright worn metallic edges along seams
        p.color = Color.argb(105, 250, 250, 246)
        p.strokeWidth = 2f
        c.drawLine(0f, size * 0.5f + 3f, size.toFloat(), size * 0.5f + 3f, p)
        c.drawLine(size * 0.5f + 3f, 0f, size * 0.5f + 3f, size.toFloat(), p)

        // Raised rivets around panel borders
        val rivetStep = (size / 8).coerceAtLeast(18)
        val rivetRad = (size * 0.014f).coerceAtLeast(2.2f)
        val margin = size * 0.045f
        val rPx = IntArray(size * size)
        alb.getPixels(rPx, 0, size, 0, 0, size, size)

        // Build height field matching seams & rivets
        for (y in 0 until size) {
            val row = y * size
            val nearSeamY = abs(y - size * 0.5f) < size * 0.016f || y < 3 || y > size - 4
            for (x in 0 until size) {
                val nearSeamX = abs(x - size * 0.5f) < size * 0.016f || x < 3 || x > size - 4
                val brush = tileNoise(x.toFloat() / size, y.toFloat() / size, 32, 911) * 0.08f
                h[row + x] = (if (nearSeamX || nearSeamY) 0.15f else 0.56f) + brush
            }
        }

        fun stampRivet(cx: Float, cy: Float) {
            p.style = Paint.Style.FILL
            p.color = Color.argb(120, 42, 42, 38)
            c.drawCircle(cx + 1.2f, cy + 1.2f, rivetRad * 1.15f, p)
            p.color = Color.argb(170, 245, 244, 236)
            c.drawCircle(cx, cy, rivetRad, p)
            val radI = rivetRad.toInt() + 1
            for (dy in -radI..radI) {
                for (dx in -radI..radI) {
                    val d = sqrt((dx * dx + dy * dy).toFloat())
                    if (d <= rivetRad) {
                        val px = (cx.toInt() + dx).coerceIn(0, size - 1)
                        val py = (cy.toInt() + dy).coerceIn(0, size - 1)
                        h[py * size + px] = (0.58f + (1f - d / rivetRad) * 0.42f)
                    }
                }
            }
        }
        var i = margin
        while (i < size - margin * 0.5f) {
            stampRivet(i, margin)
            stampRivet(i, size - margin)
            stampRivet(i, size * 0.5f - margin)
            stampRivet(i, size * 0.5f + margin)
            stampRivet(margin, i)
            stampRivet(size - margin, i)
            i += rivetStep
        }

        // Roughness/Metallic map (R = roughness, G = metallic, B = edge AO)
        val rghPx = IntArray(size * size)
        for (y in 0 until size) {
            val row = y * size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val v = y.toFloat() / size
                val dirt = fbmTile(u, v, 8, 3, 707)
                val edge = minOf(minOf(u, 1f - u), minOf(v, 1f - v))
                val wornEdge = (1f - (edge / 0.08f).coerceIn(0f, 1f))
                val rough = (0.56f + dirt * 0.28f - wornEdge * 0.26f).coerceIn(0.24f, 0.90f)
                val metal = (0.48f + wornEdge * 0.36f - dirt * 0.22f).coerceIn(0.18f, 0.92f)
                val ao = if (h[row + x] < 0.25f) 0.55f else 0.96f
                rghPx[row + x] = Color.rgb((rough * 255f).toInt(), (metal * 255f).toInt(), (ao * 255f).toInt())
            }
        }
        val rgh = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        rgh.setPixels(rghPx, 0, size, 0, 0, size, size)
        return Triple(alb, heightToNormalBitmap(h, size, 7.0f), rgh)
    }

    // ---- 4. Interlocking Tank Track Links Texture ----
    private fun makeTrackBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 32, 28))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val links = 8
        val step = size / links
        for (i in 0 until links) {
            val x = i * step
            p.color = Color.rgb(68, 64, 56)
            c.drawRoundRect((x + 3).toFloat(), 10f, (x + step - 3).toFloat(), size - 10f, 5f, 5f, p)
            p.color = Color.rgb(92, 84, 72)
            c.drawRect((x + 6).toFloat(), 26f, (x + step - 6).toFloat(), size * 0.42f, p)
            c.drawRect((x + 6).toFloat(), size * 0.58f, (x + step - 6).toFloat(), size - 26f, p)
            p.color = Color.rgb(112, 92, 68) // dusty cleats
            c.drawRect((x + 2).toFloat(), size * 0.47f, (x + step - 2).toFloat(), size * 0.53f, p)
        }
        return bmp
    }

    // ---- 5. Weathered Concrete & Corrugated Metal PBR Set ----
    private fun buildConcretePbrSet(size: Int): Pair<Bitmap, Bitmap> {
        val h = FloatArray(size * size)
        val px = IntArray(size * size)
        val inv = 1f / size
        for (y in 0 until size) {
            val v = y * inv
            val row = y * size
            for (x in 0 until size) {
                val u = x * inv
                val n = fbmTile(u, v, 8, 4, 404)
                val grain = tileNoise(u, v, 64, 606)
                val formLine = if ((y % (size / 4)) < 3) 0.25f else 0f
                val stain = ((1f - v) * 0.18f + (n - 0.5f) * 0.25f).coerceIn(0f, 0.35f)
                val hv = (n * 0.6f + grain * 0.4f) * (1f - formLine)
                h[row + x] = hv
                val lum = (158f + hv * 58f - stain * 45f).toInt().coerceIn(70, 225)
                px[row + x] = Color.rgb(lum, (lum * 0.98f).toInt(), (lum * 0.92f).toInt())
            }
        }
        val alb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        alb.setPixels(px, 0, size, 0, 0, size, size)
        // Hairline cracks & rebar damage hints
        val c = Canvas(alb)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(120, 48, 44, 38)
        p.strokeWidth = 2f
        val rng = Random(512)
        repeat(6) {
            var cx = rng.nextFloat() * size
            var cy = rng.nextFloat() * size
            val path = Path().apply { moveTo(cx, cy) }
            repeat(5) {
                cx += (rng.nextFloat() - 0.5f) * size * 0.18f
                cy += rng.nextFloat() * size * 0.14f
                path.lineTo(cx, cy)
            }
            p.style = Paint.Style.STROKE
            c.drawPath(path, p)
        }
        return alb to heightToNormalBitmap(h, size, 5.5f)
    }

    // ---- 6. Woven Burlap Sandbag PBR Set ----
    private fun buildSandbagPbrSet(size: Int): Pair<Bitmap, Bitmap> {
        val h = FloatArray(size * size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(160, 136, 98))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rows = 4
        val rowH = size / rows
        val bagW = size / 3
        for (r in 0 until rows) {
            val y0 = r * rowH
            val shift = if (r % 2 == 0) 0 else bagW / 2
            for (x in -bagW until size + bagW step bagW) {
                val bx0 = (x + shift + 2).toFloat()
                val by0 = (y0 + 3).toFloat()
                val bx1 = (x + shift + bagW - 2).toFloat()
                val by1 = (y0 + rowH - 3).toFloat()
                p.style = Paint.Style.FILL
                p.color = Color.rgb(186 + (r * 7) % 16, 160 + (x * 3) % 14, 118)
                c.drawRoundRect(bx0, by0, bx1, by1, rowH * 0.42f, rowH * 0.42f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = (size * 0.018f).coerceAtLeast(2f)
                p.color = Color.argb(150, 74, 58, 38)
                c.drawRoundRect(bx0, by0, bx1, by1, rowH * 0.42f, rowH * 0.42f, p)
            }
        }
        val inv = 1f / size
        for (y in 0 until size) {
            val ry = (y % rowH).toFloat() / rowH
            val wy = sin(ry * 3.14159f)
            val rowIdx = y / rowH
            val shift = if (rowIdx % 2 == 0) 0 else bagW / 2
            for (x in 0 until size) {
                val rx = (((x - shift) % bagW + bagW) % bagW).toFloat() / bagW
                val wx = sin(rx * 3.14159f)
                val weave = (sin(x * 0.8f) * sin(y * 0.8f)) * 0.05f
                h[y * size + x] = (wx * wy * 0.88f + weave + tileNoise(x * inv, y * inv, 32, 99) * 0.08f).coerceIn(0f, 1f)
            }
        }
        return bmp to heightToNormalBitmap(h, size, 8.5f)
    }

    // ---- 7. Stitched Metallic-Fabric Airship Envelope PBR Set ----
    private fun buildBlimpFabricSet(size: Int): Pair<Bitmap, Bitmap> {
        val h = FloatArray(size * size)
        val px = IntArray(size * size)
        val inv = 1f / size
        for (y in 0 until size) {
            val v = y * inv
            val ribY = abs((v * 10f) - kotlin.math.round(v * 10f))
            val seamY = if (ribY < 0.05f) 0.15f else 1f
            for (x in 0 until size) {
                val u = x * inv
                val ribX = sin(u * 6.283f * 12f) * 0.5f + 0.5f
                val weave = tileNoise(u, v, 48, 333) * 0.12f
                val hv = (0.35f + ribX * 0.55f + weave) * seamY
                h[y * size + x] = hv
                val shade = (162f + hv * 62f).toInt().coerceIn(90, 232)
                px[y * size + x] = Color.rgb(shade, (shade * 0.98f).toInt(), (shade * 0.94f).toInt())
            }
        }
        val alb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        alb.setPixels(px, 0, size, 0, 0, size, size)
        return alb to heightToNormalBitmap(h, size, 7.5f)
    }

    // ---- 8. Animated Water Wave Normal Map ----
    private fun makeWaterNormalBitmap(size: Int): Bitmap {
        val h = FloatArray(size * size)
        val inv = 1f / size
        for (y in 0 until size) {
            val v = y * inv
            for (x in 0 until size) {
                val u = x * inv
                val w1 = sin((u * 4f + v * 2f) * 6.283f) * 0.28f
                val w2 = cos((u * 3f - v * 5f) * 6.283f) * 0.24f
                val w3 = fbmTile(u, v, 10, 3, 2025) * 0.48f
                h[y * size + x] = w1 + w2 + w3
            }
        }
        return heightToNormalBitmap(h, size, 6.2f)
    }

    // ---- 9. Alpha-Cutout Detailed Pine Branch Texture ----
    private fun makePineBranchBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(177)
        val cx = size * 0.5f
        val cy = size * 0.5f
        // Central woody twig spokes radiating outward
        p.strokeWidth = 6f
        p.color = Color.rgb(72, 52, 34)
        for (b in 0 until 7) {
            val ang = (b / 7f) * 6.283f + (rng.nextFloat() - 0.5f) * 0.22f
            val rEnd = size * (0.36f + rng.nextFloat() * 0.11f)
            val ex = cx + cos(ang) * rEnd
            val ey = cy + sin(ang) * rEnd
            c.drawLine(cx, cy, ex, ey, p)

            // Dense layered pine needles radiating from each bough
            val needles = 38
            for (k in 0 until needles) {
                val t = 0.18f + (k.toFloat() / needles) * 0.85f
                val bx = cx + cos(ang) * rEnd * t
                val by = cy + sin(ang) * rEnd * t
                val side = if (k % 2 == 0) 1f else -1f
                val nAng = ang + side * (0.55f + rng.nextFloat() * 0.5f)
                val nLen = size * (0.06f + (1f - t * 0.55f) * 0.09f)
                val gVar = 62 + rng.nextInt(54)
                p.color = Color.rgb((gVar * 0.52f).toInt(), gVar, (gVar * 0.42f).toInt())
                p.strokeWidth = 3.6f + rng.nextFloat() * 2.2f
                c.drawLine(bx, by, bx + cos(nAng) * nLen, by + sin(nAng) * nLen, p)
            }
        }
        // Dark interior needle cluster for volumetric fullness
        for (i in 0 until 80) {
            val ang = rng.nextFloat() * 6.283f
            val rad = rng.nextFloat() * size * 0.26f
            val gVar = 50 + rng.nextInt(44)
            p.color = Color.rgb((gVar * 0.50f).toInt(), gVar, (gVar * 0.40f).toInt())
            p.strokeWidth = 5f
            val lx = cx + cos(ang) * rad
            val ly = cy + sin(ang) * rad
            c.drawCircle(lx, ly, 5f + rng.nextFloat() * 7f, p)
        }
        return bmp
    }

    // ---- 10. Alpha-Cutout Lush Oak Leaf Cluster Texture ----
    private fun makeOakFoliageBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(488)
        val cx = size * 0.5f
        val cy = size * 0.5f
        for (i in 0 until 135) {
            val ang = rng.nextFloat() * 6.283f
            val rad = sqrt(rng.nextFloat()) * size * 0.40f
            val lx = cx + cos(ang) * rad
            val ly = cy + sin(ang) * rad
            val distNorm = rad / (size * 0.40f)
            val baseG = (68 + (distNorm * 58f).toInt() + rng.nextInt(28)).coerceIn(48, 168)
            val baseR = (baseG * (0.64f + rng.nextFloat() * 0.16f)).toInt().coerceIn(32, 130)
            val baseB = (baseG * 0.36f).toInt().coerceIn(22, 80)
            p.color = Color.rgb(baseR, baseG, baseB)
            c.save()
            c.translate(lx, ly)
            c.rotate(rng.nextFloat() * 360f)
            val rw = size * (0.042f + rng.nextFloat() * 0.032f)
            val rh = rw * 0.62f
            c.drawOval(-rw, -rh, rw, rh, p)
            c.restore()
        }
        return bmp
    }

    // ---- 11. Rough Vertical Fissured Bark Texture ----
    private fun makeBarkBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        val inv = 1f / size
        for (y in 0 until size) {
            val v = y * inv
            for (x in 0 until size) {
                val u = x * inv
                val ridge = fbmTile(u * 2.5f, v * 0.4f, 10, 4, 654)
                val fine = tileNoise(u, v, 32, 912)
                val hv = ridge * 0.72f + fine * 0.28f
                val r = (58f + hv * 64f).toInt().coerceIn(32, 132)
                val g = (44f + hv * 48f).toInt().coerceIn(24, 104)
                val b = (30f + hv * 32f).toInt().coerceIn(18, 72)
                px[y * size + x] = Color.rgb(r, g, b)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    // ---- 12. Alpha-Cutout Grass Tuft & Fern Frond Textures ----
    private fun makeGrassTuftBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(777)
        for (i in 0 until 26) {
            val bx = size * (0.12f + rng.nextFloat() * 0.76f)
            val lean = (bx - size * 0.5f) * 0.52f + (rng.nextFloat() - 0.5f) * size * 0.22f
            val h = size * (0.48f + rng.nextFloat() * 0.46f)
            val w = size * (0.022f + rng.nextFloat() * 0.018f)
            val shade = 140 + rng.nextInt(100)
            p.color = Color.rgb((shade * 0.78f).toInt(), shade, (shade * 0.62f).toInt())
            val path = Path().apply {
                moveTo(bx - w, size.toFloat())
                quadTo(bx + lean * 0.45f, size - h * 0.55f, bx + lean, size - h)
                quadTo(bx + lean * 0.45f + w * 0.5f, size - h * 0.52f, bx + w, size.toFloat())
                close()
            }
            c.drawPath(path, p)
        }
        return bmp
    }

    private fun makeFernBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (f in -2..2) {
            val stemX = size * 0.5f + f * size * 0.06f
            val tipX = size * 0.5f + f * size * 0.20f
            val tipY = size * (0.12f + abs(f) * 0.12f)
            p.color = Color.rgb(122, 168, 92)
            p.strokeWidth = 3.5f
            c.drawLine(stemX, size.toFloat(), tipX, tipY, p)
            for (k in 1..10) {
                val t = k / 11f
                val px = stemX + (tipX - stemX) * t
                val py = size + (tipY - size) * t
                val leafletLen = size * 0.11f * (1f - t * 0.62f)
                p.color = Color.rgb((135 + k * 5).coerceAtMost(215), (175 + k * 4).coerceAtMost(235), (85 + k * 3).coerceAtMost(140))
                c.drawOval(px - leafletLen, py - 6f, px, py + 6f, p)
                c.drawOval(px, py - 6f, px + leafletLen, py + 6f, p)
            }
        }
        return bmp
    }

    // ---- 13. Camo Canvas ----
    private fun makeCamoBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(108, 112, 76))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(303)
        val palette = intArrayOf(Color.rgb(70, 78, 48), Color.rgb(138, 118, 82), Color.rgb(54, 58, 40), Color.rgb(92, 98, 62))
        for (i in 0 until 42) {
            p.color = palette[i % palette.size]
            c.drawOval(
                rng.nextFloat() * size - 28f,
                rng.nextFloat() * size - 20f,
                rng.nextFloat() * size + 42f,
                rng.nextFloat() * size + 32f,
                p
            )
        }
        return bmp
    }

    // ---- 14. VFX, Crater, Ember, Spark & Tread Textures ----
    private fun makeSoftCircleBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            size / 2f, size / 2f, size / 2f,
            intArrayOf(Color.argb(255, 255, 255, 255), Color.argb(170, 255, 255, 255), Color.argb(40, 255, 255, 255), Color.argb(0, 255, 255, 255)),
            floatArrayOf(0f, 0.42f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun makeShockwaveBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        p.color = Color.argb(235, 255, 238, 190)
        c.drawCircle(size / 2f, size / 2f, size * 0.42f, p)
        p.strokeWidth = 5f
        p.color = Color.argb(165, 255, 255, 255)
        c.drawCircle(size / 2f, size / 2f, size * 0.34f, p)
        return bmp
    }

    private fun makeSparkBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.48f,
            intArrayOf(Color.argb(255, 255, 255, 230), Color.argb(220, 255, 190, 70), Color.argb(0, 255, 80, 10)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(size * 0.05f, size * 0.32f, size * 0.95f, size * 0.68f, p)
        return bmp
    }

    private fun makeCraterBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = size * 0.5f
        val cy = size * 0.5f
        p.shader = RadialGradient(
            cx, cy, size * 0.48f,
            intArrayOf(
                Color.argb(248, 12, 10, 9),
                Color.argb(232, 34, 26, 20),
                Color.argb(185, 76, 58, 40),
                Color.argb(95, 106, 84, 58),
                Color.argb(0, 90, 70, 48)
            ),
            floatArrayOf(0f, 0.32f, 0.58f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, size * 0.48f, p)
        // Radial scorch ejecta rays
        p.shader = null
        val rng = Random(420)
        for (i in 0 until 24) {
            val ang = (i / 24f) * 6.283f + (rng.nextFloat() - 0.5f) * 0.25f
            val r0 = size * 0.22f
            val r1 = size * (0.38f + rng.nextFloat() * 0.11f)
            p.color = Color.argb(105, 18, 14, 10)
            p.strokeWidth = 3f + rng.nextFloat() * 6f
            c.drawLine(cx + cos(ang) * r0, cy + sin(ang) * r0, cx + cos(ang) * r1, cy + sin(ang) * r1, p)
        }
        return bmp
    }

    private fun makeEmberBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = size * 0.5f
        val cy = size * 0.5f
        p.shader = RadialGradient(
            cx, cy, size * 0.28f,
            intArrayOf(Color.argb(245, 255, 165, 42), Color.argb(170, 235, 78, 12), Color.argb(0, 120, 20, 0)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, size * 0.28f, p)
        p.shader = null
        val rng = Random(991)
        for (i in 0 until 18) {
            val ang = rng.nextFloat() * 6.283f
            val rad = rng.nextFloat() * size * 0.22f
            p.color = Color.argb(230, 255, 205, 85)
            c.drawCircle(cx + cos(ang) * rad, cy + sin(ang) * rad, 2.5f + rng.nextFloat() * 4f, p)
        }
        return bmp
    }

    private fun makeTreadBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.argb(185, 38, 30, 22)
        for (x in 12 until size step 18) {
            c.drawRect(x.toFloat(), 10f, (x + 9).toFloat(), 32f, p)
            c.drawRect(x.toFloat(), size - 32f, (x + 9).toFloat(), size - 10f, p)
        }
        return bmp
    }
}
