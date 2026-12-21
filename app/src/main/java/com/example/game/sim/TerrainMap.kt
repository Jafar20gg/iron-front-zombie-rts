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
    val gridRes = 128
    val halfSize = campaign.mapHalfSize
    val cellSize = (halfSize * 2f) / gridRes

    private val heights = FloatArray((gridRes + 1) * (gridRes + 1))
    private val roadMask = FloatArray((gridRes + 1) * (gridRes + 1))
    private val waterMask = BooleanArray((gridRes + 1) * (gridRes + 1))
    private val bridgeMask = BooleanArray((gridRes + 1) * (gridRes + 1))

    val props: List<RenderProp>
    val grassInstances: List<GrassInstance>
    val flagPositions: List<Pair<Float, Float>>
    val zombieSpawnPositions: List<Pair<Float, Float>>
    val townCenters: List<Pair<Float, Float>>
    val forestCenters: List<Pair<Float, Float>>
    val playerHqPos: Pair<Float, Float>
    val enemyHqPos: Pair<Float, Float>

    init {
        val h = halfSize
        when (campaign.id) {
            CampaignId.NORMANDY -> {
                playerHqPos = Pair(-h * 0.36f, h * 0.34f)
                enemyHqPos = Pair(h * 0.62f, -h * 0.56f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.44f, -h * 0.28f),
                    Pair(h * 0.42f, h * 0.26f),
                    Pair(h * 0.22f, -h * 0.42f)
                )
            }
            CampaignId.KURSK -> {
                playerHqPos = Pair(-h * 0.38f, h * 0.32f)
                enemyHqPos = Pair(h * 0.64f, -h * 0.52f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.36f, -h * 0.42f),
                    Pair(h * 0.38f, h * 0.38f),
                    Pair(h * 0.28f, -h * 0.36f)
                )
            }
            CampaignId.NORTH_AFRICA -> {
                playerHqPos = Pair(-h * 0.36f, h * 0.36f)
                enemyHqPos = Pair(h * 0.60f, -h * 0.58f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.46f, -h * 0.22f),
                    Pair(h * 0.44f, h * 0.22f),
                    Pair(h * 0.20f, -h * 0.44f)
                )
            }
            CampaignId.FINAL_SIEGE -> {
                playerHqPos = Pair(-h * 0.40f, h * 0.34f)
                enemyHqPos = Pair(h * 0.66f, -h * 0.56f)
                flagPositions = listOf(
                    Pair(0f, 0f),
                    Pair(-h * 0.44f, -h * 0.36f),
                    Pair(h * 0.42f, h * 0.34f),
                    Pair(h * 0.26f, -h * 0.42f)
                )
            }
        }

        // Ruined town / abandoned city sectors across the giant map
        townCenters = listOf(
            Pair(h * 0.14f, -h * 0.14f),   // Central ruined city
            Pair(-h * 0.50f, -h * 0.22f),  // Northwest industrial outskirts
            Pair(h * 0.46f, h * 0.18f),    // Southeast abandoned village
            Pair(h * 0.08f, h * 0.56f)     // Southern ruined depot town
        )

        // Dense forest cluster zones framing the battlefield and hiding zombie hordes
        forestCenters = listOf(
            Pair(-h * 0.72f, -h * 0.68f),
            Pair(0f, -h * 0.72f),
            Pair(h * 0.72f, -h * 0.62f),
            Pair(h * 0.74f, -h * 0.08f),
            Pair(h * 0.66f, h * 0.64f),
            Pair(-h * 0.74f, h * 0.06f),
            Pair(-h * 0.18f, h * 0.72f),
            Pair(-h * 0.68f, h * 0.66f)
        )

        // 6 distant zombie spawn sectors in forest edges & ruined city sectors
        zombieSpawnPositions = listOf(
            Pair(h * 0.62f, -h * 0.58f),
            Pair(h * 0.10f, -h * 0.72f),
            Pair(-h * 0.68f, -h * 0.62f),
            Pair(h * 0.72f, -h * 0.05f),
            Pair(h * 0.58f, h * 0.58f),
            Pair(-h * 0.70f, -h * 0.06f)
        )

        buildHeightmap()
        props = buildProps()
        grassInstances = buildGrassInstances()
    }

    private fun idx(gx: Int, gz: Int): Int = gz * (gridRes + 1) + gx

    private fun buildHeightmap() {
        val h = halfSize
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

                // Wide flat plateau around Player HQ for custom base building
                y = flattenAround(x, z, playerHqPos.first, playerHqPos.second, 30f, 1.35f, y)
                // Flat grounds around distant hive anchor & ruined town centers
                y = flattenAround(x, z, enemyHqPos.first, enemyHqPos.second, 16f, 1.4f, y)
                for (tc in townCenters) {
                    y = flattenAround(x, z, tc.first, tc.second, 20f, 1.45f, y)
                }
                // Flatten tactical capture plateaus
                for (fp in flagPositions) {
                    val target = when (campaign.id) {
                        CampaignId.FINAL_SIEGE -> 3.4f
                        CampaignId.NORTH_AFRICA -> 3.1f
                        else -> 2.9f
                    }
                    y = flattenAround(x, z, fp.first, fp.second, 9.5f, target, y)
                }

                // Expanded dirt supply road network across the giant map
                val road = computeRoadWeight(x, z)
                roadMask[i] = road

                // Wide river cutting diagonally across the valley with 4 stone bridges
                val riverCenterZ = when (campaign.id) {
                    CampaignId.NORMANDY -> sin(x * 0.026f) * 18f
                    CampaignId.KURSK -> -h * 0.06f + sin(x * 0.021f) * 24f
                    CampaignId.NORTH_AFRICA -> 9999f
                    CampaignId.FINAL_SIEGE -> sin(x * 0.028f) * 15f
                }

                val distToRiver = if (campaign.id == CampaignId.NORTH_AFRICA) {
                    val dx = x - 18f
                    val dz = z + 20f
                    sqrt(dx * dx + dz * dz) - 9.5f
                } else {
                    abs(z + x * 0.30f - riverCenterZ)
                }

                val riverHalfWidth = when (campaign.id) {
                    CampaignId.NORMANDY -> 6.8f
                    CampaignId.KURSK -> 5.6f
                    CampaignId.NORTH_AFRICA -> 0f
                    CampaignId.FINAL_SIEGE -> 7.2f
                }

                val onBridge = if (campaign.id != CampaignId.NORTH_AFRICA) {
                    val b1 = abs(x - 0f) < 5.6f && distToRiver < riverHalfWidth + 3.2f
                    val b2 = abs(x + h * 0.36f) < 5.2f && distToRiver < riverHalfWidth + 3.2f
                    val b3 = abs(x - h * 0.36f) < 5.2f && distToRiver < riverHalfWidth + 3.2f
                    val b4 = abs(x + h * 0.66f) < 4.8f && distToRiver < riverHalfWidth + 3.2f
                    b1 || b2 || b3 || b4
                } else false

                bridgeMask[i] = onBridge

                if (campaign.id != CampaignId.NORTH_AFRICA && distToRiver < riverHalfWidth + 4.4f && !onBridge) {
                    val t = ((distToRiver - riverHalfWidth) / 4.4f).coerceIn(0f, 1f)
                    val smooth = t * t * (3f - 2f * t)
                    val bankY = campaign.waterLevel - 1.7f
                    y = bankY * (1f - smooth) + y * smooth
                } else if (onBridge) {
                    y = maxOf(y, campaign.waterLevel + 0.72f)
                } else if (campaign.id == CampaignId.NORTH_AFRICA && distToRiver < 3.0f) {
                    y = campaign.waterLevel - 0.85f
                }

                heights[i] = y
                waterMask[i] = !onBridge && y < campaign.waterLevel + 0.08f
            }
        }
    }

    private fun normandyHeight(x: Float, z: Float): Float {
        var y = 1.0f + sin(x * 0.025f) * cos(z * 0.025f) * 1.65f
        y += ridge(x, z, -60f, 38f, 34f, 4.4f)
        y += ridge(x, z, 65f, -40f, 36f, 4.8f)
        y += ridge(x, z, -85f, -55f, 32f, 4.0f)
        y += ridge(x, z, 82f, 68f, 35f, 4.3f)
        y += sin(x * 0.07f + z * 0.055f) * 0.42f
        return y
    }

    private fun kurskHeight(x: Float, z: Float): Float {
        var y = 0.85f + sin(x * 0.020f) * 1.15f + cos(z * 0.022f) * 1.05f
        y += ridge(x, z, -55f, -62f, 40f, 3.8f)
        y += ridge(x, z, 62f, 58f, 38f, 4.0f)
        y += ridge(x, z, 95f, -35f, 34f, 3.6f)
        y += sin(x * 0.05f - z * 0.045f) * 0.28f
        return y
    }

    private fun africaHeight(x: Float, z: Float): Float {
        var y = 0.75f + sin(x * 0.026f + cos(z * 0.018f)) * 1.35f
        y += plateau(x, z, -68f, -34f, 32f, 4.8f)
        y += plateau(x, z, 66f, 32f, 34f, 4.6f)
        y += plateau(x, z, 0f, -60f, 26f, 4.1f)
        y += plateau(x, z, 82f, -72f, 28f, 5.0f)
        return y
    }

    private fun siegeHeight(x: Float, z: Float): Float {
        var y = 1.15f + sin(x * 0.024f) * cos(z * 0.026f) * 1.8f
        y += plateau(x, z, 0f, 0f, 24f, 4.4f)
        y += plateau(x, z, -70f, -58f, 30f, 5.2f)
        y += plateau(x, z, 72f, 54f, 32f, 5.0f)
        y += ridge(x, z, 88f, -78f, 40f, 5.4f)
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
        // Main highway: Player HQ -> Center -> East Town / Enemy Hive
        r = maxOf(r, distToSegmentWeight(x, z, playerHqPos.first, playerHqPos.second, 0f, 0f, 4.4f))
        r = maxOf(r, distToSegmentWeight(x, z, enemyHqPos.first, enemyHqPos.second, 0f, 0f, 4.4f))
        // Perimeter ring connecting flags & ruined town sectors
        if (flagPositions.size >= 4) {
            r = maxOf(r, distToSegmentWeight(x, z, playerHqPos.first, playerHqPos.second, flagPositions[1].first, flagPositions[1].second, 3.6f))
            r = maxOf(r, distToSegmentWeight(x, z, playerHqPos.first, playerHqPos.second, flagPositions[2].first, flagPositions[2].second, 3.6f))
            r = maxOf(r, distToSegmentWeight(x, z, flagPositions[1].first, flagPositions[1].second, flagPositions[3].first, flagPositions[3].second, 3.2f))
            r = maxOf(r, distToSegmentWeight(x, z, flagPositions[2].first, flagPositions[2].second, flagPositions[3].first, flagPositions[3].second, 3.2f))
        }
        for (tc in townCenters) {
            r = maxOf(r, distToSegmentWeight(x, z, tc.first - 18f, tc.second, tc.first + 18f, tc.second, 3.2f))
            r = maxOf(r, distToSegmentWeight(x, z, tc.first, tc.second - 18f, tc.first, tc.second + 18f, 3.2f))
        }
        // Connect zombie spawn roads toward town/center
        for (zs in zombieSpawnPositions) {
            r = maxOf(r, distToSegmentWeight(x, z, zs.first, zs.second, 0f, 0f, 2.8f))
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
        val rng = Random(campaign.id.ordinal * 7331 + 1945)
        val list = mutableListOf<RenderProp>()

        // Supply tents & parked logistics behind player HQ (leave front clear for player's own walls!)
        val hx = playerHqPos.first
        val hz = playerHqPos.second
        val campProps = listOf(
            Triple(hx - 10.5f, hz + 8.5f, 5),
            Triple(hx - 14.0f, hz + 3.0f, 5),
            Triple(hx - 6.8f, hz + 10.5f, 7),
            Triple(hx - 8.2f, hz + 4.2f, 6),
            Triple(hx + 4.5f, hz + 9.2f, 6)
        )
        for ((px, pz, k) in campProps) {
            if (!isWater(px, pz)) {
                list.add(RenderProp(px, heightAt(px, pz), pz, 1.0f, -0.78f + rng.nextFloat() * 0.4f, kind = k))
            }
        }

        // Zombie spawn hives (glowing infected nests, kind = 17)
        for ((zx, zz) in zombieSpawnPositions) {
            if (!isWater(zx, zz)) {
                list.add(RenderProp(zx, heightAt(zx, zz), zz, 1.35f, rng.nextFloat() * 6.28f, kind = 17))
                // Surrounding rubble & ruined barriers around each hive
                for (k in 0 until 3) {
                    val a = rng.nextFloat() * 6.28f
                    val r = 6f + rng.nextFloat() * 6f
                    val rx = zx + cos(a) * r
                    val rz = zz + sin(a) * r
                    if (!isWater(rx, rz)) {
                        list.add(RenderProp(rx, heightAt(rx, rz), rz, 1.0f + rng.nextFloat() * 0.4f, a, kind = 11))
                    }
                }
            }
        }

        // Abandoned City / Town Sectors: ruined houses (14), warehouses (15), concrete blocks (16), bunkers (2)
        for (tc in townCenters) {
            val offsets = listOf(
                Triple(-12f, -10f, 14),
                Triple(12f, -10f, 15),
                Triple(-11f, 11f, 14),
                Triple(13f, 11f, 14),
                Triple(-20f, 2f, 15),
                Triple(21f, -2f, 14),
                Triple(0f, -18f, 14),
                Triple(2f, 19f, 2)
            )
            for ((ox, oz, kind) in offsets) {
                val tx = tc.first + ox + (rng.nextFloat() - 0.5f) * 3.5f
                val tz = tc.second + oz + (rng.nextFloat() - 0.5f) * 3.5f
                if (isWater(tx, tz) || isBridge(tx, tz)) continue
                if (dist(tx, tz, playerHqPos.first, playerHqPos.second) < 28f) continue
                if (flagPositions.any { dist(tx, tz, it.first, it.second) < 9.5f }) continue
                val yaw = (rng.nextInt(4) * (PI.toFloat() * 0.5f)) + (rng.nextFloat() - 0.5f) * 0.08f
                val sc = 0.95f + rng.nextFloat() * 0.35f
                list.add(RenderProp(tx, heightAt(tx, tz), tz, sc, yaw, kind = kind))
            }
            // Concrete roadblocks & rubble scattered inside each town
            repeat(8) {
                val bx = tc.first + (rng.nextFloat() - 0.5f) * 34f
                val bz = tc.second + (rng.nextFloat() - 0.5f) * 34f
                if (!isWater(bx, bz) && !isBridge(bx, bz) && dist(bx, bz, playerHqPos.first, playerHqPos.second) > 22f) {
                    val rk = if (rng.nextFloat() < 0.58f) 16 else 11
                    list.add(RenderProp(bx, heightAt(bx, bz), bz, 0.85f + rng.nextFloat() * 0.4f, rng.nextFloat() * 6.28f, kind = rk))
                }
            }
        }

        // Strategic field bunkers & trenches overlooking main bridges & approaches
        val bunkerSpots = listOf(
            Pair(-26f, 22f), Pair(26f, -22f), Pair(-48f, -18f),
            Pair(52f, 22f), Pair(-12f, -54f), Pair(44f, -46f)
        )
        for ((bx, bz) in bunkerSpots) {
            if (!isWater(bx, bz) && !isBridge(bx, bz) && dist(bx, bz, playerHqPos.first, playerHqPos.second) > 22f) {
                list.add(RenderProp(bx, heightAt(bx, bz), bz, 1.12f, rng.nextFloat() * 6.28f, kind = 2))
            }
        }
        val trenchSpots = listOf(
            Triple(-22f, 12f, -0.55f), Triple(22f, -12f, 2.55f),
            Triple(-16f, -38f, 0.4f), Triple(18f, 34f, -2.7f)
        )
        for ((tx, tz, tyaw) in trenchSpots) {
            if (!isWater(tx, tz) && !isBridge(tx, tz)) {
                list.add(RenderProp(tx, heightAt(tx, tz), tz, 1.1f, tyaw, kind = 8))
            }
        }

        // Ridge boulders & limestone outcrops
        var rockPlaced = 0
        var rockAttempts = 0
        while (rockPlaced < 55 && rockAttempts < 700) {
            rockAttempts++
            val rx = (rng.nextFloat() * 2f - 1f) * (halfSize - 8f)
            val rz = (rng.nextFloat() * 2f - 1f) * (halfSize - 8f)
            val ry = heightAt(rx, rz)
            if (isWater(rx, rz) || isBridge(rx, rz) || roadAt(rx, rz) > 0.16f) continue
            if (ry < campaign.highGroundThreshold - 0.8f) continue
            if (dist(rx, rz, playerHqPos.first, playerHqPos.second) < 32f) continue
            if (flagPositions.any { dist(rx, rz, it.first, it.second) < 9f }) continue
            val sc = 1.0f + rng.nextFloat() * 1.4f
            list.add(RenderProp(rx, ry, rz, sc, rng.nextFloat() * 6.28f, kind = 3))
            rockPlaced++
        }

        // Dense clustered forest zones (pine & oak groves, palm oases on desert)
        var placed = 0
        var attempts = 0
        val maxTrees = campaign.treeDensity
        while (placed < maxTrees && attempts < maxTrees * 14) {
            attempts++
            val useCluster = rng.nextFloat() < 0.78f
            val x: Float
            val z: Float
            if (useCluster) {
                val fc = forestCenters[rng.nextInt(forestCenters.size)]
                val ang = rng.nextFloat() * 6.283f
                val rad = rng.nextFloat() * 48f
                x = (fc.first + cos(ang) * rad).coerceIn(-halfSize + 6f, halfSize - 6f)
                z = (fc.second + sin(ang) * rad).coerceIn(-halfSize + 6f, halfSize - 6f)
            } else {
                x = (rng.nextFloat() * 2f - 1f) * (halfSize - 8f)
                z = (rng.nextFloat() * 2f - 1f) * (halfSize - 8f)
            }
            if (isWater(x, z) || isBridge(x, z) || roadAt(x, z) > 0.18f) continue
            if (dist(x, z, playerHqPos.first, playerHqPos.second) < 30f) continue
            if (townCenters.any { dist(x, z, it.first, it.second) < 22f }) continue
            if (flagPositions.any { dist(x, z, it.first, it.second) < 10f }) continue
            if (zombieSpawnPositions.any { dist(x, z, it.first, it.second) < 8f }) continue
            if (list.any { (it.kind == 0 || it.kind == 10 || it.kind == 1) && dist(x, z, it.x, it.z) < 5.8f }) continue

            val kind = if (campaign.isDesert) 1 else if (rng.nextFloat() < 0.36f) 10 else 0
            list.add(
                RenderProp(
                    x = x,
                    y = heightAt(x, z),
                    z = z,
                    scale = 1.0f + rng.nextFloat() * 0.85f,
                    yaw = rng.nextFloat() * (PI.toFloat() * 2f),
                    kind = kind
                )
            )
            placed++
        }

        // Reflective puddles along valley roads (non-desert)
        if (!campaign.isDesert) {
            var puddles = 0
            var pAtt = 0
            while (puddles < 24 && pAtt < 450) {
                pAtt++
                val px = (rng.nextFloat() * 2f - 1f) * (halfSize - 12f)
                val pz = (rng.nextFloat() * 2f - 1f) * (halfSize - 12f)
                val py = heightAt(px, pz)
                if (isWater(px, pz) || isBridge(px, pz) || py > 2.2f || py < campaign.waterLevel + 0.4f) continue
                val (_, ny, _) = normalAt(px, pz)
                if (ny < 0.94f) continue
                if (dist(px, pz, playerHqPos.first, playerHqPos.second) < 20f) continue
                list.add(RenderProp(px, py + 0.03f, pz, 1.8f + rng.nextFloat() * 2.0f, rng.nextFloat() * 6.28f, kind = 12))
                puddles++
            }
        }

        // Rural wooden fences flanking approach roads
        for (i in -3..3) {
            val fx = i * 24f
            val fz = halfSize * 0.18f + (i % 2) * 8f
            if (!isWater(fx, fz) && !isBridge(fx, fz) && roadAt(fx, fz) < 0.2f && dist(fx, fz, playerHqPos.first, playerHqPos.second) > 22f) {
                list.add(RenderProp(fx, heightAt(fx, fz), fz, 1.2f, 0.22f, kind = 13))
            }
        }

        return list
    }

    private fun buildGrassInstances(): List<GrassInstance> {
        val rng = Random(campaign.id.ordinal * 9187 + 1337)
        val targetCount = if (campaign.isDesert) 620 else 2100
        val result = ArrayList<GrassInstance>(targetCount)
        val treePositions = props.filter { it.kind == 0 || it.kind == 10 || it.kind == 1 }
        var attempts = 0
        while (result.size < targetCount && attempts < targetCount * 6) {
            attempts++
            val nearTree = treePositions.isNotEmpty() && rng.nextFloat() < 0.45f
            val nearBase = rng.nextFloat() < 0.18f
            val x: Float
            val z: Float
            when {
                nearTree -> {
                    val tree = treePositions[rng.nextInt(treePositions.size)]
                    val ang = rng.nextFloat() * 6.283f
                    val rad = 2.0f + rng.nextFloat() * 9.5f
                    x = (tree.x + cos(ang) * rad).coerceIn(-halfSize + 4f, halfSize - 4f)
                    z = (tree.z + sin(ang) * rad).coerceIn(-halfSize + 4f, halfSize - 4f)
                }
                nearBase -> {
                    val ang = rng.nextFloat() * 6.283f
                    val rad = 18f + rng.nextFloat() * 44f
                    x = (playerHqPos.first + cos(ang) * rad).coerceIn(-halfSize + 4f, halfSize - 4f)
                    z = (playerHqPos.second + sin(ang) * rad).coerceIn(-halfSize + 4f, halfSize - 4f)
                }
                else -> {
                    x = (rng.nextFloat() * 2f - 1f) * (halfSize - 5f)
                    z = (rng.nextFloat() * 2f - 1f) * (halfSize - 5f)
                }
            }
            if (isWater(x, z) || isBridge(x, z)) continue
            if (roadAt(x, z) > 0.35f) continue
            val y = heightAt(x, z)
            if (y < campaign.waterLevel + 0.16f) continue
            val (_, ny, _) = normalAt(x, z)
            if (ny < 0.78f) continue
            if (dist(x, z, playerHqPos.first, playerHqPos.second) < 12f) continue

            val kindRoll = rng.nextFloat()
            val kind = when {
                campaign.isDesert -> if (kindRoll < 0.78f) 0 else 2
                nearTree && kindRoll < 0.45f -> 1
                kindRoll < 0.18f -> 2
                kindRoll < 0.32f -> 1
                else -> 0
            }
            val scaleBase = when (kind) {
                2 -> 1.3f + rng.nextFloat() * 0.9f
                1 -> 0.9f + rng.nextFloat() * 0.55f
                else -> 0.68f + rng.nextFloat() * 0.65f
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
        if (abs(x) > halfSize - 3.0f || abs(z) > halfSize - 3.0f) return false
        return !isWater(x, z)
    }
}
