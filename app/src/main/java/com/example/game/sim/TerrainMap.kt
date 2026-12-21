package com.example.game.sim

import com.example.game.data.CampaignDef
import com.example.game.data.CampaignId
import com.example.game.data.GrassInstance
import com.example.game.data.RenderProp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class TerrainMap(val campaign: CampaignDef) {
    val gridRes = 96
    val halfSize = campaign.mapHalfSize
    val cellSize = (halfSize * 2f) / gridRes

    private val heights = FloatArray((gridRes + 1) * (gridRes + 1))
    private val roadMask = FloatArray((gridRes + 1) * (gridRes + 1))
    private val waterMask = BooleanArray((gridRes + 1) * (gridRes + 1))
    private val bridgeMask = BooleanArray((gridRes + 1) * (gridRes + 1))

    val props: List<RenderProp>
    val grassInstances: List<GrassInstance>
    val flagPositions: List<Pair<Float, Float>>
    val playerHqPos: Pair<Float, Float>
    val enemyHqPos: Pair<Float, Float>

    init {
        val h = halfSize
        when (campaign.id) {
            CampaignId.NORMANDY -> {
                playerHqPos = Pair(-h * 0.68f, h * 0.62f)
                enemyHqPos = Pair(h * 0.68f, -h * 0.62f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.42f, -h * 0.28f),
                    Pair(h * 0.42f, h * 0.28f)
                )
            }
            CampaignId.KURSK -> {
                playerHqPos = Pair(-h * 0.70f, h * 0.56f)
                enemyHqPos = Pair(h * 0.70f, -h * 0.56f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.34f, -h * 0.40f),
                    Pair(h * 0.34f, h * 0.40f)
                )
            }
            CampaignId.NORTH_AFRICA -> {
                playerHqPos = Pair(-h * 0.68f, h * 0.64f)
                enemyHqPos = Pair(h * 0.68f, -h * 0.64f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.44f, -h * 0.22f),
                    Pair(h * 0.44f, h * 0.22f)
                )
            }
            CampaignId.FINAL_SIEGE -> {
                playerHqPos = Pair(-h * 0.72f, h * 0.64f)
                enemyHqPos = Pair(h * 0.72f, -h * 0.64f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.42f, -h * 0.35f),
                    Pair(h * 0.42f, h * 0.35f)
                )
            }
        }

        buildHeightmap()
        props = buildProps()
        grassInstances = buildGrassInstances()
    }

    private fun idx(gx: Int, gz: Int): Int = gz * (gridRes + 1) + gx

    private fun buildHeightmap() {
        for (gz in 0..gridRes) {
            val z = -halfSize + gz * cellSize
            for (gx in 0..gridRes) {
                val x = -halfSize + gx * cellSize
                val i = idx(gx, gz)

                var y = when (campaign.id) {
                    CampaignId.NORMANDY -> normandyHeight(x, z)
                    CampaignId.KURSK -> kurskHeight(x, z)
                    CampaignId.NORTH_AFRICA -> africaHeight(x, z)
                    CampaignId.FINAL_SIEGE -> siegeHeight(x, z)
                }

                // Flatten HQ bases smoothly so structures sit level
                y = flattenAround(x, z, playerHqPos.first, playerHqPos.second, 11.5f, 1.3f, y)
                y = flattenAround(x, z, enemyHqPos.first, enemyHqPos.second, 11.5f, 1.3f, y)

                // Flatten central & flank capture plateaus gently
                for (fp in flagPositions) {
                    val target = if (campaign.id == CampaignId.FINAL_SIEGE) 2.75f else if (campaign.id == CampaignId.NORTH_AFRICA) 2.4f else 2.25f
                    y = flattenAround(x, z, fp.first, fp.second, 6.5f, target, y)
                }

                // Dirt supply roads connecting HQ <-> flags
                val road = computeRoadWeight(x, z)
                roadMask[i] = road

                // River & bridges
                val riverCenterZ = when (campaign.id) {
                    CampaignId.NORMANDY -> sin(x * 0.08f) * 6.5f
                    CampaignId.KURSK -> -halfSize * 0.06f + sin(x * 0.055f) * 10f
                    CampaignId.NORTH_AFRICA -> 999f // arid basin, tiny oasis stream only
                    CampaignId.FINAL_SIEGE -> sin(x * 0.075f) * 5.0f
                }

                val distToRiver = if (campaign.id == CampaignId.NORTH_AFRICA) {
                    val dx = x - 8f
                    val dz = z + 10f
                    sqrt(dx * dx + dz * dz) - 4.2f
                } else {
                    abs(z + x * 0.35f - riverCenterZ)
                }

                val riverHalfWidth = when (campaign.id) {
                    CampaignId.NORMANDY -> 3.6f
                    CampaignId.KURSK -> 2.8f
                    CampaignId.NORTH_AFRICA -> 0f
                    CampaignId.FINAL_SIEGE -> 3.9f
                }

                val onBridge = if (campaign.id != CampaignId.NORTH_AFRICA) {
                    val b1 = abs(x - 0f) < 3.4f && distToRiver < riverHalfWidth + 1.8f
                    val b2 = abs(x + 19f) < 3.0f && distToRiver < riverHalfWidth + 1.8f
                    val b3 = abs(x - 19f) < 3.0f && distToRiver < riverHalfWidth + 1.8f
                    b1 || b2 || b3
                } else false

                bridgeMask[i] = onBridge

                if (campaign.id != CampaignId.NORTH_AFRICA && distToRiver < riverHalfWidth + 2.4f && !onBridge) {
                    val t = ((distToRiver - riverHalfWidth) / 2.4f).coerceIn(0f, 1f)
                    val smooth = t * t * (3f - 2f * t)
                    val bankY = campaign.waterLevel - 1.35f
                    y = bankY * (1f - smooth) + y * smooth
                } else if (onBridge) {
                    y = maxOf(y, campaign.waterLevel + 0.55f)
                } else if (campaign.id == CampaignId.NORTH_AFRICA && distToRiver < 1.5f) {
                    y = campaign.waterLevel - 0.6f
                }

                heights[i] = y
                waterMask[i] = !onBridge && y < campaign.waterLevel + 0.08f
            }
        }
    }

    private fun normandyHeight(x: Float, z: Float): Float {
        var y = 0.9f + sin(x * 0.07f) * cos(z * 0.07f) * 1.15f
        y += ridge(x, z, -18f, 12f, 11f, 3.0f)
        y += ridge(x, z, 18f, -12f, 11f, 3.2f)
        y += sin(x * 0.19f + z * 0.13f) * 0.25f
        return y
    }

    private fun kurskHeight(x: Float, z: Float): Float {
        var y = 0.75f + sin(x * 0.055f) * 0.75f + cos(z * 0.06f) * 0.65f
        y += ridge(x, z, -16f, -18f, 12f, 2.7f)
        y += ridge(x, z, 16f, 18f, 12f, 2.7f)
        y += sin(x * 0.14f - z * 0.12f) * 0.18f
        return y
    }

    private fun africaHeight(x: Float, z: Float): Float {
        var y = 0.65f + sin(x * 0.08f + cos(z * 0.05f)) * 0.9f
        y += plateau(x, z, -20f, -10f, 10f, 3.4f)
        y += plateau(x, z, 20f, 10f, 10f, 3.4f)
        y += plateau(x, z, 0f, 0f, 7.5f, 2.6f)
        return y
    }

    private fun siegeHeight(x: Float, z: Float): Float {
        var y = 1.0f + sin(x * 0.07f) * cos(z * 0.08f) * 1.25f
        y += plateau(x, z, 0f, 0f, 8.8f, 3.3f)
        y += plateau(x, z, -21f, -17f, 10f, 3.5f)
        y += plateau(x, z, 21f, 17f, 10f, 3.5f)
        y += ridge(x, z, 25f, -23f, 13f, 3.4f)
        return y
    }

    private fun ridge(x: Float, z: Float, cx: Float, cz: Float, rad: Float, amp: Float): Float {
        val dx = x - cx
        val dz = z - cz
        return amp * exp(-(dx * dx + dz * dz) / (rad * rad))
    }

    private fun plateau(x: Float, z: Float, cx: Float, cz: Float, rad: Float, amp: Float): Float {
        val d = sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz))
        if (d > rad * 1.35f) return 0f
        if (d < rad * 0.72f) return amp
        val t = (d - rad * 0.72f) / (rad * 0.63f)
        val s = 1f - (t * t * (3f - 2f * t))
        return amp * s
    }

    private fun flattenAround(
        x: Float, z: Float, cx: Float, cz: Float, rad: Float, targetY: Float, currentY: Float
    ): Float {
        val d = sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz))
        if (d > rad) return currentY
        val t = (d / rad).coerceIn(0f, 1f)
        val w = (1f - t) * (1f - t) * (3f - 2f * (1f - t))
        return currentY * (1f - w) + targetY * w
    }

    private fun computeRoadWeight(x: Float, z: Float): Float {
        var r = 0f
        r = maxOf(r, distToSegmentWeight(x, z, playerHqPos.first, playerHqPos.second, 0f, 0f, 2.8f))
        r = maxOf(r, distToSegmentWeight(x, z, enemyHqPos.first, enemyHqPos.second, 0f, 0f, 2.8f))
        if (flagPositions.size >= 3) {
            r = maxOf(r, distToSegmentWeight(x, z, playerHqPos.first, playerHqPos.second, flagPositions[1].first, flagPositions[1].second, 2.2f))
            r = maxOf(r, distToSegmentWeight(x, z, enemyHqPos.first, enemyHqPos.second, flagPositions[2].first, flagPositions[2].second, 2.2f))
            r = maxOf(r, distToSegmentWeight(x, z, flagPositions[1].first, flagPositions[1].second, flagPositions[2].first, flagPositions[2].second, 1.9f))
        }
        return r
    }

    private fun distToSegmentWeight(
        px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float, width: Float
    ): Float {
        val abx = bx - ax
        val abz = bz - az
        val lenSq = abx * abx + abz * abz
        if (lenSq < 0.001f) return 0f
        val t = (((px - ax) * abx + (pz - az) * abz) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cz = az + t * abz
        val d = sqrt((px - cx) * (px - cx) + (pz - cz) * (pz - cz))
        if (d >= width) return 0f
        return 1f - d / width
    }

    private fun buildProps(): List<RenderProp> {
        val rng = Random(campaign.id.ordinal * 7331 + 42)
        val list = mutableListOf<RenderProp>()

        // Base fortifications around BOTH Player HQ and Enemy HQ (matching reference image!)
        fun addBaseFortifications(hx: Float, hz: Float, facingYaw: Float) {
            val fx = cos(facingYaw)
            val fz = sin(facingYaw)
            val rx = -fz
            val rz = fx

            // Curved sandbag wall arc facing battlefield
            for (i in -3..3) {
                val ang = facingYaw + i * 0.28f
                val rad = 11.2f
                val sx = hx + cos(ang) * rad
                val sz = hz + sin(ang) * rad
                if (!isWater(sx, sz)) {
                    list.add(RenderProp(sx, heightAt(sx, sz), sz, 1.0f, ang + 1.57f, kind = 4))
                }
            }
            // Barbed wire stakes outside sandbag perimeter
            for (i in -4..4) {
                val ang = facingYaw + i * 0.24f
                val rad = 13.0f
                val bx = hx + cos(ang) * rad
                val bz = hz + sin(ang) * rad
                if (!isWater(bx, bz)) {
                    list.add(RenderProp(bx, heightAt(bx, bz), bz, 1.0f, ang + 1.57f, kind = 9))
                }
            }
            // Camo supply tents & ammo crate stacks behind HQ
            val tent1X = hx - fx * 6.5f + rx * 4.5f
            val tent1Z = hz - fz * 6.5f + rz * 4.5f
            if (!isWater(tent1X, tent1Z)) {
                list.add(RenderProp(tent1X, heightAt(tent1X, tent1Z), tent1Z, 1.08f, facingYaw + 0.15f, kind = 5))
            }
            val tent2X = hx - fx * 4.0f - rx * 7.2f
            val tent2Z = hz - fz * 4.0f - rz * 7.2f
            if (!isWater(tent2X, tent2Z)) {
                list.add(RenderProp(tent2X, heightAt(tent2X, tent2Z), tent2Z, 0.92f, facingYaw - 0.3f, kind = 5))
            }
            // Ammo crate stacks
            val crateSpots = arrayOf(
                Pair(hx + rx * 5.8f + fx * 2.5f, hz + rz * 5.8f + fz * 2.5f),
                Pair(hx - rx * 5.2f + fx * 3.8f, hz - rz * 5.2f + fz * 3.8f),
                Pair(hx - fx * 2.5f - rx * 3.4f, hz - fz * 2.5f - rz * 3.4f)
            )
            for ((cx, cz) in crateSpots) {
                if (!isWater(cx, cz)) {
                    list.add(RenderProp(cx, heightAt(cx, cz), cz, 1.0f, facingYaw + rng.nextFloat() * 0.6f, kind = 6))
                }
            }
            // Parked canvas supply trucks
            val truckX = hx - fx * 7.4f - rx * 2.0f
            val truckZ = hz - fz * 7.4f - rz * 2.0f
            if (!isWater(truckX, truckZ)) {
                list.add(RenderProp(truckX, heightAt(truckX, truckZ), truckZ, 1.0f, facingYaw + 0.4f, kind = 7))
            }
        }

        addBaseFortifications(playerHqPos.first, playerHqPos.second, -0.78f)
        addBaseFortifications(enemyHqPos.first, enemyHqPos.second, 2.35f)

        // Strategic dugout trenches overlooking key approaches
        val trenchSpots = listOf(
            Triple(-14f, 8f, -0.55f),
            Triple(14f, -8f, 2.55f),
            Triple(-8f, -15f, 0.4f),
            Triple(8f, 15f, -2.7f)
        )
        for ((tx, tz, tyaw) in trenchSpots) {
            if (!isWater(tx, tz) && !isBridge(tx, tz)) {
                list.add(RenderProp(tx, heightAt(tx, tz), tz, 1.05f, tyaw, kind = 8))
            }
        }

        // Strategic concrete bunkers near flanks
        val bunkerSpots = listOf(
            Pair(-halfSize * 0.30f, halfSize * 0.16f),
            Pair(halfSize * 0.30f, -halfSize * 0.16f),
            Pair(-halfSize * 0.15f, -halfSize * 0.34f),
            Pair(halfSize * 0.15f, halfSize * 0.34f)
        )
        for (spot in bunkerSpots) {
            if (!isWater(spot.first, spot.second)) {
                list.add(
                    RenderProp(
                        x = spot.first,
                        y = heightAt(spot.first, spot.second),
                        z = spot.second,
                        scale = 1.08f,
                        yaw = rng.nextFloat() * (PI.toFloat() * 2f),
                        kind = 2
                    )
                )
            }
        }

        // Limestone rock outcrop clusters on elevated ridges (echoing reference image!)
        var rockPlaced = 0
        var rockAttempts = 0
        while (rockPlaced < 34 && rockAttempts < 400) {
            rockAttempts++
            val rx = (rng.nextFloat() * 2f - 1f) * (halfSize - 5f)
            val rz = (rng.nextFloat() * 2f - 1f) * (halfSize - 5f)
            val ry = heightAt(rx, rz)
            if (isWater(rx, rz) || roadAt(rx, rz) > 0.18f) continue
            if (ry < campaign.highGroundThreshold - 0.55f) continue
            if (dist(rx, rz, playerHqPos.first, playerHqPos.second) < 15f) continue
            if (dist(rx, rz, enemyHqPos.first, enemyHqPos.second) < 15f) continue
            if (flagPositions.any { dist(rx, rz, it.first, it.second) < 5.5f }) continue
            val sc = 0.85f + rng.nextFloat() * 1.15f
            list.add(RenderProp(rx, ry, rz, sc, rng.nextFloat() * 6.28f, kind = 3))
            // Secondary companion boulder
            if (rng.nextFloat() < 0.65f) {
                val ox = rx + (rng.nextFloat() - 0.5f) * 2.4f
                val oz = rz + (rng.nextFloat() - 0.5f) * 2.4f
                if (!isWater(ox, oz) && roadAt(ox, oz) < 0.18f) {
                    list.add(RenderProp(ox, heightAt(ox, oz), oz, sc * 0.58f, rng.nextFloat() * 6.28f, kind = 3))
                }
            }
            rockPlaced++
        }

        // Swaying pine/palm trees avoiding roads, water, HQ, and flags
        var attempts = 0
        var placed = 0
        while (placed < campaign.treeDensity && attempts < 1100) {
            attempts++
            val x = (rng.nextFloat() * 2f - 1f) * (halfSize - 4f)
            val z = (rng.nextFloat() * 2f - 1f) * (halfSize - 4f)
            if (isWater(x, z) || isBridge(x, z) || roadAt(x, z) > 0.22f) continue
            if (dist(x, z, playerHqPos.first, playerHqPos.second) < 14.5f) continue
            if (dist(x, z, enemyHqPos.first, enemyHqPos.second) < 14.5f) continue
            if (flagPositions.any { dist(x, z, it.first, it.second) < 6.5f }) continue
            if (list.any { dist(x, z, it.x, it.z) < 2.8f }) continue

            val kind = if (campaign.isDesert) 1 else if (rng.nextFloat() < 0.34f) 10 else 0
            list.add(
                RenderProp(
                    x = x,
                    y = heightAt(x, z),
                    z = z,
                    scale = 0.85f + rng.nextFloat() * 0.68f,
                    yaw = rng.nextFloat() * (PI.toFloat() * 2f),
                    kind = kind
                )
            )
            placed++
        }

        // Scattered rubble / small boulder clusters (kind = 11)
        var rubblePlaced = 0
        var rAtt = 0
        while (rubblePlaced < 28 && rAtt < 320) {
            rAtt++
            val rx = (rng.nextFloat() * 2f - 1f) * (halfSize - 5f)
            val rz = (rng.nextFloat() * 2f - 1f) * (halfSize - 5f)
            if (isWater(rx, rz) || isBridge(rx, rz) || roadAt(rx, rz) > 0.25f) continue
            if (dist(rx, rz, playerHqPos.first, playerHqPos.second) < 12f) continue
            if (dist(rx, rz, enemyHqPos.first, enemyHqPos.second) < 12f) continue
            list.add(RenderProp(rx, heightAt(rx, rz), rz, 0.7f + rng.nextFloat() * 0.75f, rng.nextFloat() * 6.28f, kind = 11))
            rubblePlaced++
        }

        // Reflective muddy rainwater puddles along roadsides & low valleys (kind = 12, non-desert)
        if (!campaign.isDesert) {
            var puddles = 0
            var pAtt = 0
            while (puddles < 16 && pAtt < 350) {
                pAtt++
                val px = (rng.nextFloat() * 2f - 1f) * (halfSize - 6f)
                val pz = (rng.nextFloat() * 2f - 1f) * (halfSize - 6f)
                val py = heightAt(px, pz)
                if (isWater(px, pz) || isBridge(px, pz) || py > 1.85f || py < campaign.waterLevel + 0.35f) continue
                val (_, ny, _) = normalAt(px, pz)
                if (ny < 0.94f) continue
                if (dist(px, pz, playerHqPos.first, playerHqPos.second) < 10f) continue
                if (dist(px, pz, enemyHqPos.first, enemyHqPos.second) < 10f) continue
                list.add(RenderProp(px, py + 0.03f, pz, 1.35f + rng.nextFloat() * 1.4f, rng.nextFloat() * 6.28f, kind = 12))
                puddles++
            }
        }

        // Rural wooden fences near flanks & supply road borders (kind = 13)
        val fenceSpots = listOf(
            Triple(-halfSize * 0.45f, halfSize * 0.25f, 0.42f),
            Triple(-halfSize * 0.40f, halfSize * 0.29f, 0.42f),
            Triple(halfSize * 0.45f, -halfSize * 0.25f, -2.72f),
            Triple(halfSize * 0.40f, -halfSize * 0.29f, -2.72f),
            Triple(-halfSize * 0.22f, halfSize * 0.42f, 0.12f),
            Triple(halfSize * 0.22f, -halfSize * 0.42f, 0.12f)
        )
        for ((fx, fz, fyaw) in fenceSpots) {
            if (!isWater(fx, fz) && !isBridge(fx, fz) && roadAt(fx, fz) < 0.2f) {
                list.add(RenderProp(fx, heightAt(fx, fz), fz, 1.05f, fyaw, kind = 13))
            }
        }

        return list
    }

    private fun buildGrassInstances(): List<GrassInstance> {
        val rng = Random(campaign.id.ordinal * 9187 + 1337)
        val targetCount = if (campaign.isDesert) 420 else 1600
        val result = ArrayList<GrassInstance>(targetCount)
        val treePositions = props.filter { it.kind == 0 || it.kind == 10 || it.kind == 1 }
        var attempts = 0
        while (result.size < targetCount && attempts < targetCount * 6) {
            attempts++
            // 30% chance to cluster near a tree/forest edge for lush realism
            val nearTree = treePositions.isNotEmpty() && rng.nextFloat() < 0.30f
            val x: Float
            val z: Float
            if (nearTree) {
                val tree = treePositions[rng.nextInt(treePositions.size)]
                val ang = rng.nextFloat() * 6.283f
                val rad = 1.2f + rng.nextFloat() * 4.5f
                x = (tree.x + cos(ang) * rad).coerceIn(-halfSize + 2f, halfSize - 2f)
                z = (tree.z + sin(ang) * rad).coerceIn(-halfSize + 2f, halfSize - 2f)
            } else {
                x = (rng.nextFloat() * 2f - 1f) * (halfSize - 2.5f)
                z = (rng.nextFloat() * 2f - 1f) * (halfSize - 2.5f)
            }
            if (isWater(x, z) || isBridge(x, z)) continue
            val r = roadAt(x, z)
            if (r > 0.35f) continue
            val y = heightAt(x, z)
            if (y < campaign.waterLevel + 0.14f) continue
            val (_, ny, _) = normalAt(x, z)
            if (ny < 0.78f) continue // avoid sheer vertical cliffs
            if (dist(x, z, playerHqPos.first, playerHqPos.second) < 7.8f) continue
            if (dist(x, z, enemyHqPos.first, enemyHqPos.second) < 7.8f) continue

            val kindRoll = rng.nextFloat()
            val kind = when {
                campaign.isDesert -> if (kindRoll < 0.78f) 0 else 2
                nearTree && kindRoll < 0.45f -> 1 // ferns under trees
                kindRoll < 0.16f -> 2 // lush bushes
                kindRoll < 0.30f -> 1 // ferns
                else -> 0 // grass tufts
            }
            val scaleBase = when (kind) {
                2 -> 1.15f + rng.nextFloat() * 0.75f
                1 -> 0.80f + rng.nextFloat() * 0.45f
                else -> 0.58f + rng.nextFloat() * 0.58f
            }
            val tintVar = 0.82f + rng.nextFloat() * 0.32f
            val cr: Float
            val cg: Float
            val cb: Float
            if (campaign.isDesert) {
                cr = (0.58f * tintVar).coerceAtMost(1f)
                cg = (0.52f * tintVar).coerceAtMost(1f)
                cb = (0.30f * tintVar).coerceAtMost(1f)
            } else {
                val dryMix = if (y >= campaign.highGroundThreshold) 0.35f else 0.0f
                cr = ((0.30f + dryMix * 0.22f) * tintVar).coerceAtMost(1f)
                cg = ((0.44f - dryMix * 0.04f) * tintVar).coerceAtMost(1f)
                cb = ((0.20f + dryMix * 0.02f) * tintVar).coerceAtMost(1f)
            }
            result.add(
                GrassInstance(
                    x = x, y = y, z = z,
                    scaleX = scaleBase * (0.85f + rng.nextFloat() * 0.35f),
                    scaleY = scaleBase * (0.75f + rng.nextFloat() * 0.55f),
                    yaw = rng.nextFloat() * 6.283f,
                    r = cr, g = cg, b = cb,
                    phase = rng.nextFloat() * 6.283f,
                    kind = kind
                )
            )
        }
        return result
    }

    private fun dist(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }

    fun heightGrid(gx: Int, gz: Int): Float =
        heights[idx(gx.coerceIn(0, gridRes), gz.coerceIn(0, gridRes))]

    fun roadGrid(gx: Int, gz: Int): Float =
        roadMask[idx(gx.coerceIn(0, gridRes), gz.coerceIn(0, gridRes))]

    fun bridgeGrid(gx: Int, gz: Int): Boolean =
        bridgeMask[idx(gx.coerceIn(0, gridRes), gz.coerceIn(0, gridRes))]

    fun heightAt(x: Float, z: Float): Float {
        val fx = ((x + halfSize) / cellSize).coerceIn(0f, gridRes - 0.001f)
        val fz = ((z + halfSize) / cellSize).coerceIn(0f, gridRes - 0.001f)
        val gx = fx.toInt()
        val gz = fz.toInt()
        val tx = fx - gx
        val tz = fz - gz
        val h00 = heights[idx(gx, gz)]
        val h10 = heights[idx(gx + 1, gz)]
        val h01 = heights[idx(gx, gz + 1)]
        val h11 = heights[idx(gx + 1, gz + 1)]
        val h0 = h00 + (h10 - h00) * tx
        val h1 = h01 + (h11 - h01) * tx
        return h0 + (h1 - h0) * tz
    }

    fun normalAt(x: Float, z: Float): Triple<Float, Float, Float> {
        val e = cellSize * 0.75f
        val hl = heightAt(x - e, z)
        val hr = heightAt(x + e, z)
        val hd = heightAt(x, z - e)
        val hu = heightAt(x, z + e)
        val nx = hl - hr
        val ny = 2f * e
        val nz = hd - hu
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        return Triple(nx / len, ny / len, nz / len)
    }

    fun roadAt(x: Float, z: Float): Float {
        val gx = (((x + halfSize) / cellSize).toInt()).coerceIn(0, gridRes)
        val gz = (((z + halfSize) / cellSize).toInt()).coerceIn(0, gridRes)
        return roadMask[idx(gx, gz)]
    }

    fun isWater(x: Float, z: Float): Boolean {
        val gx = (((x + halfSize) / cellSize).toInt()).coerceIn(0, gridRes)
        val gz = (((z + halfSize) / cellSize).toInt()).coerceIn(0, gridRes)
        return waterMask[idx(gx, gz)]
    }

    fun isBridge(x: Float, z: Float): Boolean {
        val gx = (((x + halfSize) / cellSize).toInt()).coerceIn(0, gridRes)
        val gz = (((z + halfSize) / cellSize).toInt()).coerceIn(0, gridRes)
        return bridgeMask[idx(gx, gz)]
    }

    fun isHighGround(x: Float, z: Float): Boolean = heightAt(x, z) >= campaign.highGroundThreshold

    fun isPassable(x: Float, z: Float): Boolean {
        if (abs(x) > halfSize - 2.2f || abs(z) > halfSize - 2.2f) return false
        return !isWater(x, z)
    }
}
