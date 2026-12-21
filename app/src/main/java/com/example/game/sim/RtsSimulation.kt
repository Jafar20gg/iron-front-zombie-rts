package com.example.game.sim

import com.example.game.data.AiAdaptationMode
import com.example.game.data.AiDifficulty
import com.example.game.data.BattleStats
import com.example.game.data.BuildingType
import com.example.game.data.CampaignId
import com.example.game.data.GameCatalog
import com.example.game.data.GamePhase
import com.example.game.data.HudSnapshot
import com.example.game.data.NationDef
import com.example.game.data.NationId
import com.example.game.data.PlacementGhost
import com.example.game.data.RenderBuilding
import com.example.game.data.RenderDecal
import com.example.game.data.RenderFlag
import com.example.game.data.RenderMuzzleFlash
import com.example.game.data.RenderParticle
import com.example.game.data.RenderPlane
import com.example.game.data.RenderPopup
import com.example.game.data.RenderProjectile
import com.example.game.data.RenderSnapshot
import com.example.game.data.RenderUnit
import com.example.game.data.RenderWreck
import com.example.game.data.SoundEffect
import com.example.game.data.SpecialCooldowns
import com.example.game.data.SpecialType
import com.example.game.data.Team
import com.example.game.data.UnitType
import com.example.game.data.UpgradeState
import com.example.game.data.UpgradeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class RtsSimulation(
    private val onSound: (SoundEffect) -> Unit
) {
    private var nextEntityId = 1
    private val rng = Random(1944)

    var terrain: TerrainMap = TerrainMap(GameCatalog.campaignById(CampaignId.NORMANDY))
        private set
    private var playerNation: NationDef = GameCatalog.nationById(NationId.USA)
    private var enemyNation: NationDef = GameCatalog.nationById(NationId.GERMANY)
    private var difficulty: AiDifficulty = AiDifficulty.BALANCED
    private var waveController = ZombieWaveController(difficulty)

    var phase: GamePhase = GamePhase.LAUNCHER
        private set

    private var simTime = 0f
    private var playerSupplies = 480f
    private var enemySupplies = 460f
    private var playerUpgrades = UpgradeState()
    private var enemyUpgrades = UpgradeState()
    private var specialCooldowns = SpecialCooldowns()

    private var playerKills = 0
    private var playerLosses = 0
    private var enemyBuildingsDestroyed = 0
    private var airstrikesCalled = 0
    private var flagsCaptured = 0

    private var showTeamColors = true
    private var notificationText: String? = null
    private var notificationTimer = 0f

    // Focus point for Action Camera when heavy clashes/explosions happen
    @Volatile var actionFocusX: Float = 0f
        private set
    @Volatile var actionFocusZ: Float = 0f
        private set
    @Volatile var actionFocusStrength: Float = 0f
        private set
    @Volatile var pendingCameraShake: Float = 0f
        private set

    private class SimUnit(
        val id: Int,
        val team: Team,
        val nation: NationDef,
        val type: UnitType,
        var x: Float,
        var z: Float,
        var bodyYaw: Float,
        var turretYaw: Float,
        var hp: Float,
        var maxHp: Float,
        var damage: Float,
        var range: Float,
        var moveSpeed: Float,
        var turnSpeed: Float,
        var fireCooldown: Float,
        var cooldownTimer: Float = 0f,
        var recoil: Float = 0f,
        var targetX: Float? = null,
        var targetZ: Float? = null,
        var targetUnitId: Int? = null,
        var targetBuildingId: Int? = null,
        var selected: Boolean = false,
        var treadPhase: Float = 0f,
        var treadDecalTimer: Float = 0f,
        var smokeTimer: Float = 0f,
        var dustTimer: Float = 0f,
        var hitFlash: Float = 0f,
        var controlGroup: Int = -1,
        var onHighGround: Boolean = false,
        var hasAura: Boolean = false,
        val radius: Float,
        val splashRadius: Float,
        val scale: Float,
        val barrelStyle: Int
    )

    private class SimBuilding(
        val id: Int,
        val team: Team,
        val nation: NationDef,
        val type: BuildingType,
        val x: Float,
        val z: Float,
        val yaw: Float,
        var turretYaw: Float,
        var hp: Float,
        val maxHp: Float,
        val radius: Float,
        var cooldownTimer: Float = 0f,
        var recoil: Float = 0f,
        var selected: Boolean = false,
        var revealed: Boolean = true,
        var onHighGround: Boolean = false,
        val productionQueue: MutableList<UnitType> = mutableListOf(),
        var productionTimer: Float = 0f,
        var currentBuildDuration: Float = 1f
    )

    private class SimFlag(
        val id: Int,
        val x: Float,
        val z: Float,
        var owner: Team = Team.NEUTRAL,
        var captureProgress: Float = 0f,
        var wavePhase: Float = 0f
    )

    private class SimProjectile(
        var x: Float,
        var y: Float,
        var z: Float,
        val vx: Float,
        var vy: Float,
        val vz: Float,
        val damage: Float,
        val team: Team,
        val splashRadius: Float,
        val antiTankBonus: Float,
        val isRocket: Boolean,
        val isTracer: Boolean,
        var life: Float = 2.6f
    )

    private class SimPlane(
        var x: Float,
        var y: Float,
        var z: Float,
        val dirX: Float,
        val dirZ: Float,
        val yaw: Float,
        val targetX: Float,
        val targetZ: Float,
        val team: Team,
        var bombsLeft: Int = 3,
        var dropTimer: Float = 0f,
        var life: Float = 9f
    )

    private class SimParticle(
        var x: Float,
        var y: Float,
        var z: Float,
        var vx: Float,
        var vy: Float,
        var vz: Float,
        var size: Float,
        var grow: Float,
        var alpha: Float,
        var r: Float,
        var g: Float,
        var b: Float,
        var life: Float,
        val maxLife: Float,
        val kind: Int,
        val gravity: Float = 0f
    )

    private class SimDecal(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val size: Float,
        var alpha: Float,
        val isCrater: Boolean,
        var emberLife: Float = 0f,
        val maxEmberLife: Float = 18f
    )

    private class SimPopup(
        var x: Float,
        var y: Float,
        var z: Float,
        val text: String,
        val colorHex: Long,
        var life: Float,
        val maxLife: Float
    )

    private class SimWreck(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val tilt: Float,
        val scale: Float,
        var smokeTimer: Float = 0.1f,
        var life: Float = 55f
    )

    private class SimMuzzleFlash(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val length: Float,
        var life: Float,
        val maxLife: Float
    )

    private val units = mutableListOf<SimUnit>()
    private val buildings = mutableListOf<SimBuilding>()
    private val flags = mutableListOf<SimFlag>()
    private val projectiles = mutableListOf<SimProjectile>()
    private val planes = mutableListOf<SimPlane>()
    private val particles = mutableListOf<SimParticle>()
    private val decals = ArrayDeque<SimDecal>(260)
    private val wrecks = ArrayDeque<SimWreck>(18)
    private val muzzleFlashes = mutableListOf<SimMuzzleFlash>()
    private val popups = mutableListOf<SimPopup>()

    private var activeGhost: PlacementGhost? = null
    private var airstrikeMarker: Pair<Float, Float>? = null
    private var airstrikeMarkerTimer = 0f
    private var incomePopupTimer = 0f

    init {
        setupBattle(CampaignId.NORMANDY, NationId.USA, AiDifficulty.BALANCED, startPlaying = false)
    }

    @Synchronized
    fun setupBattle(
        campaignId: CampaignId,
        playerNationId: NationId,
        aiDifficulty: AiDifficulty,
        startPlaying: Boolean = true
    ) {
        val campaign = GameCatalog.campaignById(campaignId)
        terrain = TerrainMap(campaign)
        playerNation = GameCatalog.nationById(playerNationId)
        enemyNation = GameCatalog.nationById(GameCatalog.defaultEnemyFor(playerNationId, campaignId))
        difficulty = aiDifficulty
        waveController = ZombieWaveController(difficulty)
        waveController.reset()

        nextEntityId = 1
        simTime = 0f
        playerSupplies = 520f
        enemySupplies = if (difficulty == AiDifficulty.HARDCORE) 580f else 440f
        playerUpgrades = UpgradeState()
        enemyUpgrades = UpgradeState()
        specialCooldowns = SpecialCooldowns()
        playerKills = 0
        playerLosses = 0
        enemyBuildingsDestroyed = 0
        airstrikesCalled = 0
        flagsCaptured = 0
        actionFocusStrength = 0f
        pendingCameraShake = 0f
        activeGhost = null
        airstrikeMarker = null
        notificationText = null

        units.clear()
        buildings.clear()
        flags.clear()
        projectiles.clear()
        planes.clear()
        particles.clear()
        decals.clear()
        wrecks.clear()
        muzzleFlashes.clear()
        popups.clear()

        // Capture flags
        terrain.flagPositions.forEachIndexed { i, fp ->
            flags.add(SimFlag(id = i + 1, x = fp.first, z = fp.second, wavePhase = i * 1.4f))
        }

        // Player starting fortified base (with sample walls, gate, barracks & watchtower)
        val phq = terrain.playerHqPos
        spawnBuildingInternal(Team.PLAYER, BuildingType.HQ, phq.first, phq.second, 0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.TANK_FACTORY, phq.first + 8.5f, phq.second - 2.0f, 0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.BARRACKS, phq.first - 8.2f, phq.second - 3.5f, 0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.SUPPLY_DEPOT, phq.first - 6.0f, phq.second + 6.5f, 0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.MG_TURRET, phq.first + 11.8f, phq.second - 7.8f, 0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.WATCHTOWER, phq.first + 2.5f, phq.second - 11.8f, 0.78f)
        // Starter defensive wall perimeter + armored gate facing NE highway
        spawnBuildingInternal(Team.PLAYER, BuildingType.ARMORED_GATE, phq.first + 11.5f, phq.second - 11.5f, -0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.CONCRETE_WALL, phq.first + 8.4f, phq.second - 14.4f, -0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.CONCRETE_WALL, phq.first + 14.6f, phq.second - 8.4f, -0.78f)
        spawnBuildingInternal(Team.PLAYER, BuildingType.SANDBAG_BUNKER, phq.first + 5.2f, phq.second - 16.5f, -0.78f)

        // Player starting battlegroup
        spawnUnitInternal(Team.PLAYER, UnitType.MEDIUM_TANK, phq.first + 11f, phq.second - 1.5f)
        spawnUnitInternal(Team.PLAYER, UnitType.LIGHT_TANK, phq.first + 5.5f, phq.second - 8.5f)
        spawnUnitInternal(Team.PLAYER, UnitType.SCOUT_TRUCK, phq.first + 15f, phq.second - 5.0f)
        spawnUnitInternal(Team.PLAYER, UnitType.INFANTRY_AT, phq.first + 1.5f, phq.second - 8.5f)
        spawnUnitInternal(Team.PLAYER, UnitType.INFANTRY_AT, phq.first - 3.5f, phq.second - 7.2f)
        spawnUnitInternal(Team.PLAYER, UnitType.COMMANDER, phq.first + 7.5f, phq.second - 4.8f)

        // Give player generous starting supplies for custom base building
        playerSupplies = 680f

        // Seed a small distant zombie scouting pack for immediate action / launcher diorama
        terrain.zombieSpawnPositions.take(3).forEachIndexed { idx, (zx, zz) ->
            val count = if (startPlaying) 2 else 3
            repeat(count) { k ->
                val type = if (k == 0 && idx == 0) UnitType.ZOMBIE_RUNNER else UnitType.ZOMBIE_WALKER
                val u = spawnUnitInternal(Team.ENEMY, type, zx + (k - 1) * 3.5f, zz + (idx - 1) * 2.5f)
                if (u != null && !startPlaying) {
                    u.targetX = phq.first + 28f
                    u.targetZ = phq.second - 28f
                }
            }
        }

        if (!startPlaying) {
            phase = GamePhase.LAUNCHER
            val focusX = phq.first + 22f
            val focusZ = phq.second - 22f
            units.filter { it.team == Team.PLAYER }.take(3).forEach {
                it.targetX = focusX - 4f; it.targetZ = focusZ + 4f
            }
        } else {
            phase = GamePhase.PLAYING
        }
    }

    @Synchronized
    fun setPhase(newPhase: GamePhase) {
        phase = newPhase
    }

    @Synchronized
    fun setShowTeamColors(show: Boolean) {
        showTeamColors = show
    }

    @Synchronized
    fun consumeCameraShake(): Float {
        val s = pendingCameraShake
        pendingCameraShake = 0f
        return s
    }

    @Synchronized
    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        if (phase == GamePhase.PAUSED || phase == GamePhase.VICTORY || phase == GamePhase.DEFEAT) {
            return
        }

        simTime += dt
        if (notificationTimer > 0f) {
            notificationTimer -= dt
            if (notificationTimer <= 0f) notificationText = null
        }
        if (airstrikeMarkerTimer > 0f) {
            airstrikeMarkerTimer -= dt
            if (airstrikeMarkerTimer <= 0f) airstrikeMarker = null
        }
        actionFocusStrength = (actionFocusStrength - dt * 0.28f).coerceAtLeast(0f)

        updateCooldowns(dt)
        updateEconomy(dt)
        updateFlags(dt)
        if (phase == GamePhase.PLAYING) {
            waveController.update(dt, this)
        }
        updateBuildings(dt)
        updateAurasAndHighGround()
        updateUnits(dt)
        updateProjectiles(dt)
        updatePlanes(dt)
        updateParticlesAndPopups(dt)

        if (phase == GamePhase.PLAYING) {
            checkWinLoss()
        } else if (phase == GamePhase.LAUNCHER) {
            val pAlive = units.count { it.team == Team.PLAYER }
            val eAlive = units.count { it.team == Team.ENEMY }
            if (pAlive < 2) spawnUnitInternal(Team.PLAYER, UnitType.MEDIUM_TANK, terrain.playerHqPos.first + 8f, terrain.playerHqPos.second - 4f)
            if (eAlive < 3 && terrain.zombieSpawnPositions.isNotEmpty()) {
                val sp = terrain.zombieSpawnPositions[0]
                spawnUnitInternal(Team.ENEMY, UnitType.ZOMBIE_WALKER, sp.first, sp.second)
            }
        }
    }

    private fun updateCooldowns(dt: Float) {
        specialCooldowns = specialCooldowns.copy(
            airstrike = (specialCooldowns.airstrike - dt).coerceAtLeast(0f),
            supplyBoost = (specialCooldowns.supplyBoost - dt).coerceAtLeast(0f),
            fieldRepair = (specialCooldowns.fieldRepair - dt).coerceAtLeast(0f),
            supplyBoostActive = (specialCooldowns.supplyBoostActive - dt).coerceAtLeast(0f),
            fieldRepairActive = (specialCooldowns.fieldRepairActive - dt).coerceAtLeast(0f)
        )
    }

    private fun computeIncomePerSec(team: Team): Float {
        val nation = if (team == Team.PLAYER) playerNation else enemyNation
        var rate = 0f
        for (b in buildings) {
            if (b.team == team) {
                rate += GameCatalog.buildingStatsMap[b.type]?.incomePerSec ?: 0f
            }
        }
        val ownedFlags = flags.count { it.owner == team }
        rate += ownedFlags * 4.2f
        rate *= nation.incomeMult
        if (team == Team.ENEMY) rate *= difficulty.incomeMult
        if (team == Team.PLAYER && specialCooldowns.supplyBoostActive > 0f) rate *= 2.0f
        return rate
    }

    private fun updateEconomy(dt: Float) {
        val pRate = computeIncomePerSec(Team.PLAYER)
        val eRate = computeIncomePerSec(Team.ENEMY)
        playerSupplies += pRate * dt
        enemySupplies += eRate * dt

        // Field repair active restores friendly units steadily
        if (specialCooldowns.fieldRepairActive > 0f) {
            val rate = 34f * playerNation.repairBonus
            for (u in units) {
                if (u.team == Team.PLAYER && u.hp < u.maxHp) {
                    u.hp = min(u.maxHp, u.hp + rate * dt)
                }
            }
        } else if (playerNation.id == NationId.UK) {
            // Subtle passive repair aura for UK near HQ
            val hq = terrain.playerHqPos
            for (u in units) {
                if (u.team == Team.PLAYER && u.hp < u.maxHp && dist(u.x, u.z, hq.first, hq.second) < 12f) {
                    u.hp = min(u.maxHp, u.hp + 7f * dt)
                }
            }
        }

        incomePopupTimer += dt
        if (incomePopupTimer >= 6.0f && phase == GamePhase.PLAYING) {
            incomePopupTimer = 0f
            flags.filter { it.owner == Team.PLAYER }.forEach { f ->
                addPopup(f.x, terrain.heightAt(f.x, f.z) + 3.2f, f.z, "+25", 0xFFE5A93C)
            }
        }
    }

    private fun updateFlags(dt: Float) {
        for (f in flags) {
            f.wavePhase += dt * 3.4f
            var pScore = 0
            var eScore = 0
            for (u in units) {
                if (dist(u.x, u.z, f.x, f.z) < 7.5f) {
                    if (u.team == Team.PLAYER) pScore++ else eScore++
                }
            }
            val net = pScore - eScore
            if (net != 0) {
                val delta = (net.coerceIn(-4, 4)) * 0.12f * dt
                val prevOwner = f.owner
                f.captureProgress = (f.captureProgress + delta).coerceIn(-1f, 1f)
                f.owner = when {
                    f.captureProgress >= 0.99f -> Team.PLAYER
                    f.captureProgress <= -0.99f -> Team.ENEMY
                    abs(f.captureProgress) < 0.2f -> Team.NEUTRAL
                    else -> f.owner
                }
                if (prevOwner != Team.PLAYER && f.owner == Team.PLAYER) {
                    flagsCaptured++
                    playerSupplies += 45f
                    addPopup(f.x, terrain.heightAt(f.x, f.z) + 4f, f.z, "+45", 0xFF56B870)
                    onSound(SoundEffect.FLAG_CAPTURE)
                }
            }
        }
    }

    private fun updateBuildings(dt: Float) {
        val iterator = buildings.iterator()
        val spawned = mutableListOf<SimUnit>()
        while (iterator.hasNext()) {
            val b = iterator.next()
            if (b.hp <= 0f) {
                if (b.team == Team.ENEMY) enemyBuildingsDestroyed++
                spawnExplosion(b.x, terrain.heightAt(b.x, b.z) + 1.0f, b.z, 2.8f, true)
                addCrater(b.x, b.z, b.radius * 1.15f)
                onSound(SoundEffect.EXPLOSION_BIG)
                registerActionFocus(b.x, b.z, 1.0f)
                pendingCameraShake = maxOf(pendingCameraShake, 0.85f)
                iterator.remove()
                continue
            }

            b.recoil = (b.recoil - dt * 4.5f).coerceAtLeast(0f)

            // Factory & Barracks unit production queue
            if ((b.type == BuildingType.TANK_FACTORY || b.type == BuildingType.BARRACKS) && b.productionQueue.isNotEmpty()) {
                val speedMult = if (b.team == Team.PLAYER && specialCooldowns.supplyBoostActive > 0f) 1.75f else 1f
                b.productionTimer += dt * speedMult
                if (b.productionTimer >= b.currentBuildDuration) {
                    val unitType = b.productionQueue.removeAt(0)
                    val dirX = cos(b.yaw)
                    val dirZ = sin(b.yaw)
                    val sx = b.x + dirX * (b.radius + 2.4f)
                    val sz = b.z + dirZ * (b.radius + 2.4f)
                    spawnUnitRaw(b.team, unitType, sx, sz)?.let { spawned.add(it) }
                    b.productionTimer = 0f
                    if (b.productionQueue.isNotEmpty()) {
                        b.currentBuildDuration = GameCatalog.unitStatsMap[b.productionQueue.first()]?.buildTime ?: 3f
                    }
                }
            }

            // Hidden Minefield detonation check
            if (b.type == BuildingType.MINEFIELD) {
                val triggerEnemy = units.firstOrNull {
                    it.team != b.team && dist(it.x, it.z, b.x, b.z) < 2.5f
                }
                if (triggerEnemy != null) {
                    val dmg = GameCatalog.buildingStatsMap[BuildingType.MINEFIELD]!!.damage
                    applySplashDamage(b.x, b.z, 4.4f, dmg, b.team, 1.4f)
                    spawnExplosion(b.x, terrain.heightAt(b.x, b.z) + 0.4f, b.z, 2.4f, true)
                    addCrater(b.x, b.z, 2.8f)
                    onSound(SoundEffect.EXPLOSION_BIG)
                    registerActionFocus(b.x, b.z, 0.85f)
                    pendingCameraShake = maxOf(pendingCameraShake, 0.5f)
                    iterator.remove()
                    continue
                }
            }

            // Defensive turrets (MG, Heavy Cannon / AT, Watchtower)
            if (b.type.isTurret) {
                val stats = GameCatalog.buildingStatsMap[b.type]!!
                b.onHighGround = terrain.isHighGround(b.x, b.z)
                val effRange = stats.range * (if (b.onHighGround) GameCatalog.HIGH_GROUND_RANGE_BONUS else 1f)
                b.cooldownTimer -= dt
                val target = findClosestEnemyUnit(b.team, b.x, b.z, effRange)
                if (target != null) {
                    val desired = atan2(target.z - b.z, target.x - b.x)
                    b.turretYaw = rotateToward(b.turretYaw, desired, 5.2f * dt)
                    if (b.cooldownTimer <= 0f) {
                        b.cooldownTimer = stats.fireCooldown
                        b.recoil = 1f
                        val isAt = b.type == BuildingType.AT_TURRET
                        val isWatchtower = b.type == BuildingType.WATCHTOWER
                        val muzzleY = terrain.heightAt(b.x, b.z) + if (isWatchtower) 4.45f else 1.45f
                        val dmg = stats.damage * (if (b.team == Team.PLAYER) playerUpgrades.dmgMultiplier else enemyUpgrades.dmgMultiplier)
                        fireProjectile(
                            b.x + cos(b.turretYaw) * 1.4f,
                            muzzleY,
                            b.z + sin(b.turretYaw) * 1.4f,
                            target.x,
                            terrain.heightAt(target.x, target.z) + 0.7f,
                            target.z,
                            speed = if (isAt) 34f else if (isWatchtower) 48f else 42f,
                            damage = dmg,
                            team = b.team,
                            splash = if (isAt) 1.5f else 0f,
                            antiTankBonus = if (isAt) 1.4f else 0.9f,
                            isRocket = false,
                            isTracer = !isAt
                        )
                        spawnMuzzleFlash(b.x + cos(b.turretYaw) * 1.7f, muzzleY, b.z + sin(b.turretYaw) * 1.7f, b.turretYaw, if (isAt) 2.2f else 1.4f)
                        onSound(if (isAt) SoundEffect.CANNON else SoundEffect.MG_BURST)
                    }
                }
            }
        }
        units.addAll(spawned)
    }

    private fun updateAurasAndHighGround() {
        val commanders = units.filter { it.type.isCommander }
        for (u in units) {
            u.onHighGround = terrain.isHighGround(u.x, u.z)
            u.hasAura = commanders.any {
                it.team == u.team && it.id != u.id && dist(it.x, it.z, u.x, u.z) <= GameCatalog.COMMANDER_AURA_RADIUS
            }
        }
    }

    private fun updateUnits(dt: Float) {
        val iterator = units.iterator()
        while (iterator.hasNext()) {
            val u = iterator.next()
            if (u.hp <= 0f) {
                if (u.team == Team.ENEMY) {
                    playerKills++
                    val bounty = if (u.type == UnitType.ZOMBIE_BOSS) 160 else if (u.type == UnitType.ZOMBIE_BRUTE) 45 else 14
                    playerSupplies += bounty
                    addPopup(u.x, terrain.heightAt(u.x, u.z) + 2.4f, u.z, "+$bounty", 0xFFE5A93C)
                } else {
                    playerLosses++
                }
                val big = u.type.isSpecialHeavy || u.type == UnitType.MEDIUM_TANK || u.type == UnitType.ZOMBIE_BRUTE
                spawnExplosion(u.x, terrain.heightAt(u.x, u.z) + 0.8f, u.z, if (big) 2.2f else 1.15f, big)
                if (!u.type.isZombie) {
                    addCrater(u.x, u.z, if (big) 2.4f else 1.35f)
                } else if (u.type == UnitType.ZOMBIE_BOSS) {
                    addCrater(u.x, u.z, 3.6f)
                }
                if (!u.type.isInfantry && !u.type.isZombie) {
                    if (wrecks.size >= 16) wrecks.removeFirst()
                    wrecks.addLast(
                        SimWreck(
                            x = u.x,
                            y = terrain.heightAt(u.x, u.z),
                            z = u.z,
                            yaw = u.bodyYaw,
                            tilt = (rng.nextFloat() - 0.5f) * 0.22f,
                            scale = u.scale
                        )
                    )
                }
                onSound(if (big) SoundEffect.EXPLOSION_BIG else SoundEffect.EXPLOSION_SMALL)
                if (big) {
                    registerActionFocus(u.x, u.z, 0.9f)
                    pendingCameraShake = maxOf(pendingCameraShake, 0.42f)
                }
                iterator.remove()
                continue
            }

            u.cooldownTimer -= dt
            u.recoil = (u.recoil - dt * 3.8f).coerceAtLeast(0f)
            u.hitFlash = (u.hitFlash - dt * 5f).coerceAtLeast(0f)

            // Damaged vehicle smoke trail (non-zombie mechanical units)
            val hpRatio = u.hp / u.maxHp
            if (hpRatio < 0.48f && !u.type.isInfantry && !u.type.isZombie) {
                u.smokeTimer -= dt
                if (u.smokeTimer <= 0f) {
                    u.smokeTimer = if (hpRatio < 0.25f) 0.14f else 0.26f
                    val uy = terrain.heightAt(u.x, u.z) + 1.2f * u.scale
                    spawnParticle(
                        u.x + (rng.nextFloat() - 0.5f) * 0.6f, uy, u.z + (rng.nextFloat() - 0.5f) * 0.6f,
                        (rng.nextFloat() - 0.5f) * 0.5f, 1.9f, (rng.nextFloat() - 0.5f) * 0.5f,
                        size = 0.7f * u.scale, grow = 1.6f, r = 0.16f, g = 0.15f, b = 0.14f, life = 1.2f, kind = 0
                    )
                }
            }

            val effRange = u.range * (if (u.onHighGround && !u.type.isZombie) GameCatalog.HIGH_GROUND_RANGE_BONUS else 1f)

            // Target acquisition (zombies prioritize weak walls/depots/nearby defenders then HQ)
            var targetUnit = u.targetUnitId?.let { tid -> units.firstOrNull { it.id == tid && it.team != u.team } }
            var targetBldg = u.targetBuildingId?.let { bid -> buildings.firstOrNull { it.id == bid && it.team != u.team && !it.type.isMine } }

            if (targetUnit == null) u.targetUnitId = null
            if (targetBldg == null) u.targetBuildingId = null

            if (u.type.isZombie) {
                if (targetUnit == null && targetBldg == null) {
                    val blockingWall = buildings.firstOrNull {
                        it.team == Team.PLAYER && it.type.isWall && dist(u.x, u.z, it.x, it.z) < it.radius + u.radius + 3.8f
                    }
                    if (blockingWall != null) {
                        targetBldg = blockingWall
                    } else {
                        targetUnit = findClosestEnemyUnit(u.team, u.x, u.z, 14f)
                        if (targetUnit == null) {
                            targetBldg = findSmartZombieBuildingTarget(u)
                        }
                    }
                }
            } else if (targetUnit == null && targetBldg == null) {
                targetUnit = findClosestEnemyUnit(u.team, u.x, u.z, effRange + 8f)
                if (targetUnit == null) {
                    targetBldg = findClosestEnemyBuilding(u.team, u.x, u.z, effRange + 6f)
                }
            }

            val engageX: Float?
            val engageZ: Float?
            val engageDist: Float
            if (targetUnit != null) {
                engageX = targetUnit.x; engageZ = targetUnit.z
                engageDist = dist(u.x, u.z, targetUnit.x, targetUnit.z)
            } else if (targetBldg != null) {
                engageX = targetBldg.x; engageZ = targetBldg.z
                engageDist = (dist(u.x, u.z, targetBldg.x, targetBldg.z) - targetBldg.radius * 0.72f).coerceAtLeast(0.1f)
            } else {
                engageX = null; engageZ = null; engageDist = Float.MAX_VALUE
            }

            // Movement steering
            var moveGoalX = u.targetX
            var moveGoalZ = u.targetZ
            if (moveGoalX == null && engageX != null && engageZ != null && engageDist > effRange * 0.90f) {
                moveGoalX = engageX
                moveGoalZ = engageZ
            }

            var moving = false
            if (moveGoalX != null && moveGoalZ != null) {
                val dx = moveGoalX - u.x
                val dz = moveGoalZ - u.z
                val d = sqrt(dx * dx + dz * dz)
                val stopDist = if (u.targetX != null) 1.5f else effRange * 0.85f
                if (d > stopDist) {
                    val desiredYaw = atan2(dz, dx)
                    u.bodyYaw = rotateToward(u.bodyYaw, desiredYaw, u.turnSpeed * dt)

                    // Simple separation force
                    var sepX = 0f
                    var sepZ = 0f
                    for (other in units) {
                        if (other.id == u.id) continue
                        val ox = u.x - other.x
                        val oz = u.z - other.z
                        val minSep = u.radius + other.radius + 0.3f
                        val dSq = ox * ox + oz * oz
                        if (dSq in 0.001f..(minSep * minSep)) {
                            val od = sqrt(dSq)
                            val push = (minSep - od) / minSep
                            sepX += (ox / od) * push * 2.4f
                            sepZ += (oz / od) * push * 2.4f
                        }
                    }

                    val stepX = (cos(u.bodyYaw) * u.moveSpeed + sepX) * dt
                    val stepZ = (sin(u.bodyYaw) * u.moveSpeed + sepZ) * dt
                    val nx = (u.x + stepX).coerceIn(-terrain.halfSize + 3f, terrain.halfSize - 3f)
                    val nz = (u.z + stepZ).coerceIn(-terrain.halfSize + 3f, terrain.halfSize - 3f)

                    // Check wall/gate collision (friendly units pass freely through ARMORED_GATE!)
                    val blockedByWall = isBlockedByFortification(u.team, nx, nz, u.radius)
                    if (!blockedByWall) {
                        if (terrain.isPassable(nx, nz)) {
                            u.x = nx; u.z = nz
                            moving = true
                        } else if (terrain.isPassable(nx, u.z)) {
                            u.x = nx
                            moving = true
                        } else if (terrain.isPassable(u.x, nz)) {
                            u.z = nz
                            moving = true
                        }
                    } else if (u.type.isZombie) {
                        // Zombie stops at wall/gate and claws it immediately
                        val wall = buildings.firstOrNull {
                            it.team == Team.PLAYER && it.type.isWall && dist(nx, nz, it.x, it.z) < it.radius + u.radius + 0.9f
                        }
                        if (wall != null) u.targetBuildingId = wall.id
                    }
                } else if (u.targetX != null && d <= stopDist) {
                    u.targetX = null
                    u.targetZ = null
                }
            }

            if (moving && !u.type.isInfantry && !u.type.isZombie) {
                u.treadPhase += dt * u.moveSpeed * 1.4f
                u.treadDecalTimer -= dt
                if (u.treadDecalTimer <= 0f) {
                    u.treadDecalTimer = 0.48f
                    addTreadDecal(u.x, u.z, u.bodyYaw, u.radius * 0.9f)
                }
                u.dustTimer -= dt
                if (u.dustTimer <= 0f) {
                    u.dustTimer = 0.22f
                    val backX = u.x - cos(u.bodyYaw) * u.radius * 0.80f
                    val backZ = u.z - sin(u.bodyYaw) * u.radius * 0.80f
                    val dy = terrain.heightAt(backX, backZ) + 0.16f
                    val pSize = 0.62f * u.scale
                    spawnParticle(
                        backX + (rng.nextFloat() - 0.5f) * 0.35f, dy, backZ + (rng.nextFloat() - 0.5f) * 0.35f,
                        (rng.nextFloat() - 0.5f) * 0.85f, 0.82f, (rng.nextFloat() - 0.5f) * 0.85f,
                        size = pSize, grow = pSize * 2.1f, r = 0.62f, g = 0.54f, b = 0.39f, life = 0.78f, kind = 3
                    )
                }
            }

            // Combat: Zombie melee vs. Player ranged turret fire
            if (engageX != null && engageZ != null && engageDist <= effRange) {
                val desiredTurret = atan2(engageZ - u.z, engageX - u.x)
                u.turretYaw = rotateToward(u.turretYaw, desiredTurret, (u.turnSpeed * 2.1f) * dt)
                val angleDiff = abs(angleDelta(u.turretYaw, desiredTurret))
                if (u.cooldownTimer <= 0f && angleDiff < (if (u.type.isZombie) 0.9f else 0.35f)) {
                    u.cooldownTimer = u.fireCooldown
                    u.recoil = 1f
                    if (u.type.isZombie) {
                        // Direct melee strike
                        val dmg = u.damage
                        if (targetUnit != null) {
                            applyDamageToUnit(targetUnit, dmg, GameCatalog.unitStatsMap[u.type]?.antiTankBonus ?: 1f)
                        } else if (targetBldg != null) {
                            applyDamageToBuilding(targetBldg, dmg)
                        }
                        if (u.type == UnitType.ZOMBIE_BOSS) {
                            applySplashDamage(engageX, engageZ, 3.2f, dmg * 0.45f, Team.ENEMY, 1.2f)
                            pendingCameraShake = maxOf(pendingCameraShake, 0.32f)
                        }
                        spawnParticle(
                            engageX, terrain.heightAt(engageX, engageZ) + 0.9f, engageZ,
                            (rng.nextFloat() - 0.5f) * 2.2f, 1.8f, (rng.nextFloat() - 0.5f) * 2.2f,
                            size = if (u.type == UnitType.ZOMBIE_BOSS) 1.3f else 0.62f, grow = 1.6f,
                            r = 0.65f, g = 0.95f, b = 0.25f, life = 0.32f, kind = 1
                        )
                    } else {
                        val auraMult = if (u.hasAura) GameCatalog.COMMANDER_DMG_BUFF else 1f
                        val dmg = u.damage * auraMult
                        val atBonus = GameCatalog.unitStatsMap[u.type]?.antiTankBonus ?: 1f
                        val uy = terrain.heightAt(u.x, u.z) + (if (u.type.isInfantry) 0.9f else 1.25f * u.scale)
                        val mx = u.x + cos(u.turretYaw) * (1.25f * u.scale)
                        val mz = u.z + sin(u.turretYaw) * (1.25f * u.scale)
                        val tzY = terrain.heightAt(engageX, engageZ) + 0.65f

                        if (u.type.isArtillery || u.barrelStyle == 2) {
                            repeat(3) { k ->
                                val spreadX = (rng.nextFloat() - 0.5f) * 3.8f
                                val spreadZ = (rng.nextFloat() - 0.5f) * 3.8f
                                fireProjectile(
                                    mx, uy + 0.4f, mz, engageX + spreadX, tzY, engageZ + spreadZ,
                                    speed = 22f + k * 1.4f, damage = dmg * 0.55f, team = u.team,
                                    splash = u.splashRadius, antiTankBonus = 1.0f,
                                    isRocket = true, isTracer = false
                                )
                            }
                            onSound(SoundEffect.ROCKET_WHOOSH)
                        } else {
                            val isMg = u.type.isScout
                            fireProjectile(
                                mx, uy, mz, engageX, tzY, engageZ,
                                speed = if (isMg) 42f else 32f,
                                damage = dmg, team = u.team,
                                splash = u.splashRadius, antiTankBonus = atBonus,
                                isRocket = false, isTracer = isMg
                            )
                            spawnMuzzleFlash(mx, uy, mz, u.turretYaw, if (u.type.isSpecialHeavy) 2.8f else if (isMg) 1.15f else 2.1f)
                            onSound(
                                when {
                                    u.type.isSpecialHeavy -> SoundEffect.HEAVY_CANNON
                                    isMg -> SoundEffect.MG_BURST
                                    else -> SoundEffect.CANNON
                                }
                            )
                        }
                    }
                }
            } else {
                u.turretYaw = rotateToward(u.turretYaw, u.bodyYaw, u.turnSpeed * dt)
            }
        }
    }

    private fun fireProjectile(
        sx: Float, sy: Float, sz: Float,
        tx: Float, ty: Float, tz: Float,
        speed: Float, damage: Float, team: Team,
        splash: Float, antiTankBonus: Float,
        isRocket: Boolean, isTracer: Boolean
    ) {
        val dx = tx - sx
        val dy = ty - sy
        val dz = tz - sz
        val distXZ = sqrt(dx * dx + dz * dz).coerceAtLeast(0.5f)
        val flightTime = (distXZ / speed).coerceIn(0.12f, 2.2f)
        val gravity = if (isRocket) 12f else 4.5f
        val vx = dx / flightTime
        val vz = dz / flightTime
        val vy = (dy + 0.5f * gravity * flightTime * flightTime) / flightTime
        projectiles.add(
            SimProjectile(sx, sy, sz, vx, vy, vz, damage, team, splash, antiTankBonus, isRocket, isTracer, flightTime + 0.4f)
        )
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val gravity = if (p.isRocket) 12f else 4.5f
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.life -= dt
            if (p.isRocket && rng.nextFloat() < 0.7f) {
                spawnParticle(p.x, p.y, p.z, 0f, 0.3f, 0f, 0.45f, 1.1f, 0.85f, 0.82f, 0.80f, life = 0.55f, kind = 0)
            }

            val groundY = terrain.heightAt(p.x, p.z)
            val hitUnit = units.firstOrNull { u ->
                u.team != p.team && dist(u.x, u.z, p.x, p.z) < u.radius + 0.55f && p.y <= groundY + 2.2f * u.scale
            }
            val hitBldg = if (hitUnit == null) buildings.firstOrNull { b ->
                b.team != p.team && !b.type.isMine && dist(b.x, b.z, p.x, p.z) < b.radius && p.y <= groundY + 3.2f
            } else null

            val hitGround = p.y <= groundY + 0.1f || p.life <= 0f
            if (hitUnit != null || hitBldg != null || hitGround) {
                if (p.splashRadius > 0.2f) {
                    applySplashDamage(p.x, p.z, p.splashRadius, p.damage, p.team, p.antiTankBonus)
                    spawnExplosion(p.x, groundY + 0.35f, p.z, p.splashRadius * 0.42f, p.isRocket)
                    if (p.isRocket || p.splashRadius > 2.2f) {
                        addCrater(p.x, p.z, p.splashRadius * 0.45f)
                        onSound(SoundEffect.EXPLOSION_SMALL)
                    }
                } else if (hitUnit != null) {
                    applyDamageToUnit(hitUnit, p.damage, p.antiTankBonus)
                    spawnExplosion(p.x, p.y, p.z, 0.55f, false)
                } else if (hitBldg != null) {
                    applyDamageToBuilding(hitBldg, p.damage)
                    spawnExplosion(p.x, p.y, p.z, 0.65f, false)
                } else if (!p.isTracer) {
                    spawnParticle(p.x, groundY + 0.2f, p.z, 0f, 1.5f, 0f, 0.6f, 1.8f, 0.55f, 0.47f, 0.33f, life = 0.5f, kind = 3)
                }
                it.remove()
            } else {
                p.vy -= gravity * dt
            }
        }
    }

    private fun applyDamageToUnit(u: SimUnit, rawDamage: Float, atBonus: Float) {
        val armorMult = if (!u.type.isInfantry) atBonus else 1f
        val highGroundDef = if (u.onHighGround) GameCatalog.HIGH_GROUND_DEFENSE_BONUS else 1f
        val auraDef = if (u.hasAura) (1f / GameCatalog.COMMANDER_ARMOR_BUFF) else 1f
        val dmg = rawDamage * armorMult * highGroundDef * auraDef
        u.hp -= dmg
        u.hitFlash = 1f
        if (dmg >= 38f && phase == GamePhase.PLAYING) {
            addPopup(u.x, terrain.heightAt(u.x, u.z) + 2.5f * u.scale, u.z, "-${dmg.toInt()}", if (u.team == Team.ENEMY) 0xFFF6C667 else 0xFFF06A5B)
        }
    }

    private fun applyDamageToBuilding(b: SimBuilding, rawDamage: Float) {
        val highGroundDef = if (b.onHighGround) GameCatalog.HIGH_GROUND_DEFENSE_BONUS else 1f
        b.hp -= rawDamage * highGroundDef
    }

    private fun applySplashDamage(cx: Float, cz: Float, radius: Float, rawDamage: Float, sourceTeam: Team, atBonus: Float) {
        for (u in units) {
            if (u.team == sourceTeam) continue
            val d = dist(u.x, u.z, cx, cz)
            if (d <= radius) {
                val falloff = 1f - (d / (radius * 1.25f)).coerceIn(0f, 0.72f)
                applyDamageToUnit(u, rawDamage * falloff, atBonus)
            }
        }
        for (b in buildings) {
            if (b.team == sourceTeam || b.type.isMine) continue
            val d = dist(b.x, b.z, cx, cz) - b.radius * 0.5f
            if (d <= radius) {
                val falloff = 1f - (d.coerceAtLeast(0f) / (radius * 1.25f)).coerceIn(0f, 0.75f)
                applyDamageToBuilding(b, rawDamage * falloff)
            }
        }
    }

    private fun updatePlanes(dt: Float) {
        val it = planes.iterator()
        while (it.hasNext()) {
            val pl = it.next()
            pl.x += pl.dirX * 26f * dt
            pl.z += pl.dirZ * 26f * dt
            pl.life -= dt

            val distToTarget = dist(pl.x, pl.z, pl.targetX, pl.targetZ)
            pl.dropTimer -= dt
            if (pl.bombsLeft > 0 && distToTarget < 11f && pl.dropTimer <= 0f) {
                pl.bombsLeft--
                pl.dropTimer = 0.24f
                val bx = pl.x + (rng.nextFloat() - 0.5f) * 3.5f
                val bz = pl.z + (rng.nextFloat() - 0.5f) * 3.5f
                val by = terrain.heightAt(bx, bz)
                applySplashDamage(bx, bz, 6.2f, 155f, pl.team, 1.3f)
                spawnExplosion(bx, by + 0.6f, bz, 3.2f, true)
                addCrater(bx, bz, 3.3f)
                onSound(SoundEffect.EXPLOSION_BIG)
                registerActionFocus(bx, bz, 1.0f)
                pendingCameraShake = maxOf(pendingCameraShake, 0.72f)
            }

            if (pl.life <= 0f || abs(pl.x) > terrain.halfSize + 28f || abs(pl.z) > terrain.halfSize + 28f) {
                it.remove()
            }
        }
    }

    private fun updateParticlesAndPopups(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIt.remove()
                continue
            }
            p.vy -= p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.size += p.grow * dt
            p.alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
        }

        val popIt = popups.iterator()
        while (popIt.hasNext()) {
            val pop = popIt.next()
            pop.life -= dt
            pop.y += dt * 1.9f
            if (pop.life <= 0f) popIt.remove()
        }

        val mfIt = muzzleFlashes.iterator()
        while (mfIt.hasNext()) {
            val mf = mfIt.next()
            mf.life -= dt
            if (mf.life <= 0f) mfIt.remove()
        }

        for (d in decals) {
            if (d.emberLife > 0f) d.emberLife = (d.emberLife - dt).coerceAtLeast(0f)
        }

        val wIt = wrecks.iterator()
        while (wIt.hasNext()) {
            val w = wIt.next()
            w.life -= dt
            if (w.life <= 0f) {
                wIt.remove()
                continue
            }
            w.smokeTimer -= dt
            if (w.smokeTimer <= 0f) {
                w.smokeTimer = 0.28f
                spawnParticle(
                    w.x + (rng.nextFloat() - 0.5f) * 0.6f,
                    w.y + 0.7f * w.scale,
                    w.z + (rng.nextFloat() - 0.5f) * 0.6f,
                    0.35f + (rng.nextFloat() - 0.5f) * 0.4f,
                    1.6f + rng.nextFloat() * 0.9f,
                    -0.25f + (rng.nextFloat() - 0.5f) * 0.4f,
                    size = 0.8f * w.scale, grow = 1.9f * w.scale,
                    r = 0.14f, g = 0.13f, b = 0.12f, life = 1.8f, kind = 0
                )
                if (w.life > 20f && rng.nextFloat() < 0.55f) {
                    spawnParticle(
                        w.x + (rng.nextFloat() - 0.5f) * 0.4f,
                        w.y + 0.55f * w.scale,
                        w.z + (rng.nextFloat() - 0.5f) * 0.4f,
                        0f, 1.3f, 0f,
                        size = 0.55f * w.scale, grow = 0.8f,
                        r = 0.98f, g = 0.45f, b = 0.12f, life = 0.36f, kind = 1
                    )
                }
            }
        }
    }

    private fun spawnExplosion(x: Float, y: Float, z: Float, scale: Float, heavy: Boolean) {
        // Core fireball
        spawnParticle(x, y + 0.3f, z, 0f, 1.4f, 0f, 1.1f * scale, 3.8f * scale, 1f, 0.65f, 0.16f, life = 0.42f, kind = 1)
        spawnParticle(x, y + 0.6f, z, 0f, 2.2f, 0f, 0.8f * scale, 2.8f * scale, 1f, 0.92f, 0.55f, life = 0.25f, kind = 1)
        // Shockwave ring
        if (heavy) {
            spawnParticle(x, y + 0.12f, z, 0f, 0f, 0f, 1.2f * scale, 9.5f * scale, 1f, 0.82f, 0.48f, life = 0.5f, kind = 4)
        }
        // Dark smoke plume
        val smokeCount = if (heavy) 6 else 3
        repeat(smokeCount) {
            spawnParticle(
                x + (rng.nextFloat() - 0.5f) * scale * 1.2f,
                y + 0.5f,
                z + (rng.nextFloat() - 0.5f) * scale * 1.2f,
                (rng.nextFloat() - 0.5f) * 1.8f,
                2.2f + rng.nextFloat() * 1.8f,
                (rng.nextFloat() - 0.5f) * 1.8f,
                size = 0.9f * scale, grow = 2.0f * scale,
                r = 0.18f, g = 0.16f, b = 0.14f, life = 1.35f, kind = 0
            )
        }
        // Flying debris chunks
        val debrisCount = if (heavy) 8 else 4
        repeat(debrisCount) {
            spawnParticle(
                x, y + 0.4f, z,
                (rng.nextFloat() - 0.5f) * 9.8f * scale * 0.55f,
                4.8f + rng.nextFloat() * 5.2f,
                (rng.nextFloat() - 0.5f) * 9.8f * scale * 0.55f,
                size = 0.26f * scale, grow = 0f,
                r = 0.30f, g = 0.24f, b = 0.18f, life = 0.90f, kind = 2, gravity = 14.5f
            )
        }
        // Hot flying incandescent sparks (bloom-ready!)
        val sparkCount = if (heavy) 14 else 6
        repeat(sparkCount) {
            val ang = rng.nextFloat() * 6.283f
            val spd = (3.5f + rng.nextFloat() * 7.5f) * (if (heavy) 1.25f else 0.9f)
            spawnParticle(
                x, y + 0.45f, z,
                cos(ang) * spd, 4.0f + rng.nextFloat() * 6.5f, sin(ang) * spd,
                size = (0.16f + rng.nextFloat() * 0.14f) * scale, grow = -0.05f,
                r = 2.6f, g = 1.45f + rng.nextFloat() * 0.6f, b = 0.35f, life = 0.45f + rng.nextFloat() * 0.4f, kind = 6, gravity = 13f
            )
        }
    }

    private fun spawnMuzzleFlash(x: Float, y: Float, z: Float, yaw: Float = 0f, length: Float = 2.0f) {
        if (muzzleFlashes.size >= 24) muzzleFlashes.removeAt(0)
        muzzleFlashes.add(SimMuzzleFlash(x, y, z, yaw, length, 0.16f, 0.16f))
        spawnParticle(x, y, z, cos(yaw) * 2.2f, 0.25f, sin(yaw) * 2.2f, 0.85f, 3.2f, 1f, 0.72f, 0.26f, life = 0.20f, kind = 5)
        // Puff of grey gunsmoke drifting away from barrel
        spawnParticle(x + cos(yaw) * 0.5f, y + 0.1f, z + sin(yaw) * 0.5f, cos(yaw) * 1.4f, 0.9f, sin(yaw) * 1.4f, 0.65f, 2.2f, 0.78f, 0.76f, 0.70f, life = 0.72f, kind = 0)
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        size: Float, grow: Float,
        r: Float, g: Float, b: Float,
        life: Float, kind: Int, gravity: Float = 0f
    ) {
        if (particles.size >= 260) particles.removeAt(0)
        particles.add(SimParticle(x, y, z, vx, vy, vz, size, grow, 1f, r, g, b, life, life, kind, gravity))
    }

    private fun addCrater(x: Float, z: Float, size: Float) {
        if (decals.size >= 240) decals.removeFirst()
        val emberDur = 14f + rng.nextFloat() * 10f
        decals.addLast(SimDecal(x, terrain.heightAt(x, z) + 0.05f, z, rng.nextFloat() * 6.28f, size, 0.96f, true, emberLife = emberDur, maxEmberLife = emberDur))
    }

    private fun addTreadDecal(x: Float, z: Float, yaw: Float, size: Float) {
        if (decals.size >= 240) decals.removeFirst()
        decals.addLast(SimDecal(x, terrain.heightAt(x, z) + 0.03f, z, yaw, size, 0.52f, false, emberLife = 0f))
    }

    private fun addPopup(x: Float, y: Float, z: Float, text: String, colorHex: Long) {
        if (popups.size >= 24) popups.removeAt(0)
        popups.add(SimPopup(x, y, z, text, colorHex, 1.35f, 1.35f))
    }

    private fun registerActionFocus(x: Float, z: Float, strength: Float) {
        if (strength >= actionFocusStrength * 0.7f) {
            actionFocusX = x
            actionFocusZ = z
            actionFocusStrength = strength
        }
    }

    private fun checkWinLoss() {
        val playerHqAlive = buildings.any { it.team == Team.PLAYER && it.type == BuildingType.HQ }
        if (!playerHqAlive) {
            phase = GamePhase.DEFEAT
            onSound(SoundEffect.DEFEAT)
        } else if (waveController.allWavesCleared) {
            phase = GamePhase.VICTORY
            onSound(SoundEffect.VICTORY)
        }
    }

    private fun spawnUnitInternal(team: Team, type: UnitType, x: Float, z: Float): SimUnit? {
        val u = spawnUnitRaw(team, type, x, z) ?: return null
        units.add(u)
        return u
    }

    private fun spawnUnitRaw(team: Team, type: UnitType, x: Float, z: Float): SimUnit? {
        val nation = if (team == Team.PLAYER) playerNation else enemyNation
        val upg = if (team == Team.PLAYER) playerUpgrades else enemyUpgrades
        val base = GameCatalog.unitStatsMap[type] ?: return null
        val waveScale = if (type.isZombie) 1f + (waveController.waveNumber - 1) * 0.08f else 1f
        val diffHp = if (team == Team.ENEMY) difficulty.hpMult * waveScale else 1f
        val specialHp = if (type.isSpecialHeavy && !type.isZombie) nation.specialHpBonus else 1f
        val specialDmg = if (type.isSpecialHeavy && !type.isZombie) nation.specialDmgBonus else 1f
        val sx = x.coerceIn(-terrain.halfSize + 4f, terrain.halfSize - 4f)
        val sz = z.coerceIn(-terrain.halfSize + 4f, terrain.halfSize - 4f)
        val yaw = if (team == Team.PLAYER) -0.78f else 2.35f
        val maxHp = base.maxHp * (if (type.isZombie) 1f else nation.armorMult * upg.hpMultiplier) * diffHp * specialHp
        val scale = when {
            type == UnitType.ZOMBIE_BOSS -> 2.15f
            type == UnitType.ZOMBIE_BRUTE -> 1.48f
            type == UnitType.ZOMBIE_RUNNER -> 0.92f
            type == UnitType.ZOMBIE_WALKER -> 0.98f
            type.isSpecialHeavy -> nation.specialScale
            type.isInfantry -> 0.72f
            else -> 1.0f
        }
        return SimUnit(
            id = nextEntityId++,
            team = team,
            nation = nation,
            type = type,
            x = sx,
            z = sz,
            bodyYaw = yaw,
            turretYaw = yaw,
            hp = maxHp,
            maxHp = maxHp,
            damage = base.damage * (if (type.isZombie) waveScale else nation.dmgMult * upg.dmgMultiplier) * specialDmg,
            range = base.range * (if (type.isZombie) 1f else nation.rangeMult * upg.rangeMultiplier),
            moveSpeed = base.moveSpeed * (if (type.isZombie) 1f else nation.speedMult * upg.speedMultiplier),
            turnSpeed = base.turnSpeed,
            fireCooldown = base.fireCooldown,
            radius = base.radius,
            splashRadius = base.splashRadius * (if (type.isZombie) 1f else nation.splashMult),
            scale = scale,
            barrelStyle = if (type.isSpecialHeavy && !type.isZombie) nation.barrelStyle else if (type.isArtillery) 2 else 0
        )
    }

    private fun spawnBuildingInternal(team: Team, type: BuildingType, x: Float, z: Float, yaw: Float): SimBuilding {
        val nation = if (team == Team.PLAYER) playerNation else enemyNation
        val stats = GameCatalog.buildingStatsMap[type]!!
        val b = SimBuilding(
            id = nextEntityId++,
            team = team,
            nation = nation,
            type = type,
            x = x,
            z = z,
            yaw = yaw,
            turretYaw = yaw,
            hp = stats.maxHp,
            maxHp = stats.maxHp,
            radius = stats.radius,
            revealed = team == Team.PLAYER || !type.isMine,
            onHighGround = terrain.isHighGround(x, z)
        )
        buildings.add(b)
        return b
    }

    private fun applyUpgradesToTeam(team: Team) {
        val nation = if (team == Team.PLAYER) playerNation else enemyNation
        val upg = if (team == Team.PLAYER) playerUpgrades else enemyUpgrades
        val diffHp = if (team == Team.ENEMY) difficulty.hpMult else 1f
        for (u in units) {
            if (u.team != team) continue
            val base = GameCatalog.unitStatsMap[u.type] ?: continue
            val specialHp = if (u.type.isSpecialHeavy) nation.specialHpBonus else 1f
            val specialDmg = if (u.type.isSpecialHeavy) nation.specialDmgBonus else 1f
            val ratio = (u.hp / u.maxHp).coerceIn(0f, 1f)
            u.maxHp = base.maxHp * nation.armorMult * upg.hpMultiplier * diffHp * specialHp
            u.hp = (u.maxHp * ratio).coerceAtLeast(1f)
            u.damage = base.damage * nation.dmgMult * upg.dmgMultiplier * specialDmg
            u.range = base.range * nation.rangeMult * upg.rangeMultiplier
            u.moveSpeed = base.moveSpeed * nation.speedMult * upg.speedMultiplier
        }
    }

    // ---- Player Command API ----

    @Synchronized
    fun queueUnit(type: UnitType): Boolean {
        if (phase != GamePhase.PLAYING || type.isZombie) return false
        val stats = GameCatalog.unitStatsMap[type] ?: return false
        if (playerSupplies < stats.cost) return false
        val producers = if (type.isInfantry) {
            buildings.filter { it.team == Team.PLAYER && (it.type == BuildingType.BARRACKS || it.type == BuildingType.TANK_FACTORY) }
        } else {
            buildings.filter { it.team == Team.PLAYER && it.type == BuildingType.TANK_FACTORY }
        }
        if (producers.isEmpty()) return false
        val maxCap = buildings.filter { it.team == Team.PLAYER }
            .sumOf { GameCatalog.buildingStatsMap[it.type]?.supplyCapBonus ?: 0 }.coerceAtLeast(24)
        val allProducers = buildings.filter { it.team == Team.PLAYER && (it.type == BuildingType.BARRACKS || it.type == BuildingType.TANK_FACTORY) }
        val currentTotal = units.count { it.team == Team.PLAYER } + allProducers.sumOf { it.productionQueue.size }
        if (currentTotal >= maxCap) return false

        val bestProducer = producers.minBy { it.productionQueue.size }
        playerSupplies -= stats.cost
        bestProducer.productionQueue.add(type)
        if (bestProducer.productionQueue.size == 1) {
            bestProducer.productionTimer = 0f
            bestProducer.currentBuildDuration = stats.buildTime
        }
        onSound(SoundEffect.UI_CLICK)
        return true
    }

    @Synchronized
    fun purchaseUpgrade(type: UpgradeType): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val cost = playerUpgrades.costOf(type)
        if (cost <= 0 || playerSupplies < cost) return false
        playerSupplies -= cost
        playerUpgrades = playerUpgrades.upgrade(type)
        applyUpgradesToTeam(Team.PLAYER)
        onSound(SoundEffect.UPGRADE_DONE)
        return true
    }

    fun snapPlacement(type: BuildingType, worldX: Float, worldZ: Float, yaw: Float): Triple<Float, Float, Float> {
        if (!type.isWall) return Triple(worldX, worldZ, yaw)
        val spacing = if (type == BuildingType.ARMORED_GATE) 4.4f else 4.1f
        // Snap cleanly to the nearest existing wall/gate endpoint along its axis
        val nearest = buildings.filter { it.team == Team.PLAYER && it.type.isWall }
            .minByOrNull { dist(it.x, it.z, worldX, worldZ) }
        if (nearest != null && dist(nearest.x, nearest.z, worldX, worldZ) <= 6.8f) {
            val dx = cos(nearest.yaw)
            val dz = sin(nearest.yaw)
            val side = if ((worldX - nearest.x) * dx + (worldZ - nearest.z) * dz >= 0f) 1f else -1f
            val sx = nearest.x + dx * side * spacing
            val sz = nearest.z + dz * side * spacing
            return Triple(sx, sz, nearest.yaw)
        }
        // Fallback: subtle 2.0f tactical grid snap
        val gx = kotlin.math.round(worldX / 2f) * 2f
        val gz = kotlin.math.round(worldZ / 2f) * 2f
        return Triple(gx, gz, yaw)
    }

    @Synchronized
    fun updatePlacementGhost(type: BuildingType?, worldX: Float, worldZ: Float, yaw: Float) {
        if (type == null) {
            activeGhost = null
            return
        }
        val stats = GameCatalog.buildingStatsMap[type] ?: return
        val (sx, sz, syaw) = snapPlacement(type, worldX, worldZ, yaw)
        val valid = isValidBuildingPlacement(Team.PLAYER, type, sx, sz, stats.radius)
        activeGhost = PlacementGhost(type, sx, terrain.heightAt(sx, sz), sz, syaw, stats.radius, valid)
    }

    @Synchronized
    fun confirmBuildingPlacement(type: BuildingType, worldX: Float, worldZ: Float, yaw: Float): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val stats = GameCatalog.buildingStatsMap[type] ?: return false
        if (playerSupplies < stats.cost) return false
        val (sx, sz, syaw) = snapPlacement(type, worldX, worldZ, yaw)
        if (!isValidBuildingPlacement(Team.PLAYER, type, sx, sz, stats.radius)) return false
        playerSupplies -= stats.cost
        spawnBuildingInternal(Team.PLAYER, type, sx, sz, syaw)
        activeGhost = null
        onSound(SoundEffect.BUILD_PLACE)
        return true
    }

    private fun isValidBuildingPlacement(team: Team, type: BuildingType, x: Float, z: Float, radius: Float): Boolean {
        if (abs(x) > terrain.halfSize - radius - 4f || abs(z) > terrain.halfSize - radius - 4f) return false
        if (terrain.isWater(x, z) || terrain.isBridge(x, z)) return false
        val minSpacing = if (type.isWall) 0.12f else 0.75f
        if (buildings.any {
                val bothWalls = type.isWall && it.type.isWall
                val gap = if (bothWalls) 3.4f else it.radius + radius + minSpacing
                dist(it.x, it.z, x, z) < gap
            }
        ) return false
        if (flags.any { dist(it.x, it.z, x, z) < 5.5f }) return false
        if (terrain.zombieSpawnPositions.any { dist(it.first, it.second, x, z) < 16f }) return false
        return true
    }

    @Synchronized
    fun triggerSpecial(type: SpecialType, targetX: Float = 0f, targetZ: Float = 0f): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val cost = GameCatalog.specialCost(type)
        if (specialCooldowns.remaining(type) > 0f || playerSupplies < cost) return false
        playerSupplies -= cost
        when (type) {
            SpecialType.AIRSTRIKE -> {
                specialCooldowns = specialCooldowns.copy(airstrike = GameCatalog.specialCooldown(type))
                airstrikesCalled++
                launchAirstrike(Team.PLAYER, targetX, targetZ)
                airstrikeMarker = Pair(targetX, targetZ)
                airstrikeMarkerTimer = 4.2f
            }
            SpecialType.SUPPLY_BOOST -> {
                specialCooldowns = specialCooldowns.copy(
                    supplyBoost = GameCatalog.specialCooldown(type),
                    supplyBoostActive = 12f
                )
                playerSupplies += 110f
                val hq = terrain.playerHqPos
                addPopup(hq.first, terrain.heightAt(hq.first, hq.second) + 4f, hq.second, "+110", 0xFFE5A93C)
                onSound(SoundEffect.UPGRADE_DONE)
            }
            SpecialType.FIELD_REPAIR -> {
                specialCooldowns = specialCooldowns.copy(
                    fieldRepair = GameCatalog.specialCooldown(type),
                    fieldRepairActive = 10f
                )
                onSound(SoundEffect.UPGRADE_DONE)
            }
        }
        return true
    }

    private fun launchAirstrike(team: Team, targetX: Float, targetZ: Float) {
        val dirX = if (team == Team.PLAYER) 0.85f else -0.85f
        val dirZ = if (team == Team.PLAYER) -0.52f else 0.52f
        val yaw = atan2(dirZ, dirX)
        val perpX = -dirZ
        val perpZ = dirX
        for (i in -1..1) {
            val offset = i * 4.5f
            val startX = targetX - dirX * 58f + perpX * offset - abs(i) * dirX * 4f
            val startZ = targetZ - dirZ * 58f + perpZ * offset - abs(i) * dirZ * 4f
            planes.add(
                SimPlane(
                    x = startX,
                    y = terrain.heightAt(targetX, targetZ) + 14.5f + abs(i) * 1.2f,
                    z = startZ,
                    dirX = dirX,
                    dirZ = dirZ,
                    yaw = yaw,
                    targetX = targetX + perpX * offset * 0.6f,
                    targetZ = targetZ + perpZ * offset * 0.6f,
                    team = team
                )
            )
        }
        onSound(SoundEffect.PLANE_FLYBY)
        registerActionFocus(targetX, targetZ, 1.0f)
    }

    @Synchronized
    fun selectSingleAt(worldX: Float, worldZ: Float, additive: Boolean = false): Boolean {
        val pickedUnit = units.filter { it.team == Team.PLAYER }
            .minByOrNull { dist(it.x, it.z, worldX, worldZ) }
            ?.takeIf { dist(it.x, it.z, worldX, worldZ) <= it.radius + 1.8f }
        val pickedBldg = if (pickedUnit == null) {
            buildings.filter { it.team == Team.PLAYER }
                .minByOrNull { dist(it.x, it.z, worldX, worldZ) }
                ?.takeIf { dist(it.x, it.z, worldX, worldZ) <= it.radius + 1.4f }
        } else null

        if (!additive) {
            units.forEach { it.selected = false }
            buildings.forEach { it.selected = false }
        }
        if (pickedUnit != null) {
            pickedUnit.selected = true
            onSound(SoundEffect.UI_CLICK)
            return true
        }
        if (pickedBldg != null) {
            pickedBldg.selected = true
            onSound(SoundEffect.UI_CLICK)
            return true
        }
        return false
    }

    @Synchronized
    fun selectInScreenBox(
        minX: Float, minY: Float, maxX: Float, maxY: Float,
        projector: (Float, Float, Float) -> Pair<Float, Float>?
    ) {
        units.forEach { it.selected = false }
        buildings.forEach { it.selected = false }
        var count = 0
        for (u in units) {
            if (u.team != Team.PLAYER) continue
            val pt = projector(u.x, terrain.heightAt(u.x, u.z) + 0.8f, u.z) ?: continue
            if (pt.first in minX..maxX && pt.second in minY..maxY) {
                u.selected = true
                count++
            }
        }
        if (count > 0) onSound(SoundEffect.UI_CLICK)
    }

    @Synchronized
    fun clearSelection() {
        units.forEach { it.selected = false }
        buildings.forEach { it.selected = false }
    }

    @Synchronized
    fun stopSelectedUnits() {
        units.filter { it.selected }.forEach {
            it.targetX = null
            it.targetZ = null
            it.targetUnitId = null
            it.targetBuildingId = null
        }
        onSound(SoundEffect.UI_CLICK)
    }

    @Synchronized
    fun saveControlGroup(group: Int) {
        units.filter { it.controlGroup == group }.forEach { it.controlGroup = -1 }
        units.filter { it.selected }.forEach { it.controlGroup = group }
        onSound(SoundEffect.UI_CLICK)
    }

    @Synchronized
    fun selectControlGroup(group: Int) {
        val grouped = units.filter { it.team == Team.PLAYER && it.controlGroup == group }
        if (grouped.isNotEmpty()) {
            units.forEach { it.selected = false }
            buildings.forEach { it.selected = false }
            grouped.forEach { it.selected = true }
            onSound(SoundEffect.UI_CLICK)
        }
    }

    @Synchronized
    fun issueOrderAt(worldX: Float, worldZ: Float) {
        val selectedUnits = units.filter { it.team == Team.PLAYER && it.selected }
        if (selectedUnits.isEmpty()) return

        val enemyUnit = units.filter { it.team == Team.ENEMY }
            .minByOrNull { dist(it.x, it.z, worldX, worldZ) }
            ?.takeIf { dist(it.x, it.z, worldX, worldZ) <= it.radius + 2.2f }
        val enemyBldg = if (enemyUnit == null) {
            buildings.filter { it.team == Team.ENEMY && !it.type.isMine }
                .minByOrNull { dist(it.x, it.z, worldX, worldZ) }
                ?.takeIf { dist(it.x, it.z, worldX, worldZ) <= it.radius + 2.0f }
        } else null

        if (enemyUnit != null) {
            selectedUnits.forEach {
                it.targetUnitId = enemyUnit.id
                it.targetBuildingId = null
                it.targetX = null
                it.targetZ = null
            }
            onSound(SoundEffect.ORDER_MOVE)
            return
        }
        if (enemyBldg != null) {
            selectedUnits.forEach {
                it.targetBuildingId = enemyBldg.id
                it.targetUnitId = null
                it.targetX = null
                it.targetZ = null
            }
            onSound(SoundEffect.ORDER_MOVE)
            return
        }

        // Formation move grid
        val cols = sqrt(selectedUnits.size.toFloat()).toInt().coerceAtLeast(1)
        val spacing = 2.8f
        selectedUnits.forEachIndexed { idx, u ->
            val r = idx / cols
            val c = idx % cols
            val ox = (c - (cols - 1) * 0.5f) * spacing
            val oz = (r - (selectedUnits.size / cols) * 0.5f) * spacing
            u.targetX = (worldX + ox).coerceIn(-terrain.halfSize + 2.5f, terrain.halfSize - 2.5f)
            u.targetZ = (worldZ + oz).coerceIn(-terrain.halfSize + 2.5f, terrain.halfSize - 2.5f)
            u.targetUnitId = null
            u.targetBuildingId = null
        }
        spawnParticle(worldX, terrain.heightAt(worldX, worldZ) + 0.15f, worldZ, 0f, 0f, 0f, 0.8f, 3.8f, 0.9f, 0.66f, 0.24f, life = 0.45f, kind = 4)
        onSound(SoundEffect.ORDER_MOVE)
    }

    // ---- Zombie Wave & Smart Targeting Hooks ----

    fun countAliveZombies(): Int = units.count { it.team == Team.ENEMY && it.type.isZombie }

    private fun isBlockedByFortification(team: Team, x: Float, z: Float, unitRadius: Float): Boolean {
        for (b in buildings) {
            if (!b.type.isWall) continue
            // Friendly units walk freely through Armored Gates!
            if (b.type.isGate && b.team == team) continue
            val d = dist(x, z, b.x, b.z)
            if (d < b.radius * 0.72f + unitRadius * 0.65f) return true
        }
        return false
    }

    private fun findSmartZombieBuildingTarget(u: SimUnit): SimBuilding? {
        val playerBldgs = buildings.filter { it.team == Team.PLAYER && !it.type.isMine }
        if (playerBldgs.isEmpty()) return null
        // Runners prefer exposed supply depots and rear structures
        if (u.type == UnitType.ZOMBIE_RUNNER) {
            val depot = playerBldgs.filter { it.type == BuildingType.SUPPLY_DEPOT }
                .minByOrNull { dist(u.x, u.z, it.x, it.z) }
            if (depot != null) return depot
        }
        // Brutes & Walkers break nearby weak walls/barricades blocking their lane, or rush turrets/HQ
        val weakWall = playerBldgs.filter { it.type.isWall && dist(u.x, u.z, it.x, it.z) < 28f }
            .minByOrNull { dist(u.x, u.z, it.x, it.z) + (it.hp / it.maxHp) * 6f }
        if (weakWall != null) return weakWall
        return playerBldgs.minByOrNull { dist(u.x, u.z, it.x, it.z) }
    }

    fun spawnZombieFromSector(type: UnitType, sectorIdx: Int) {
        val spawns = terrain.zombieSpawnPositions
        if (spawns.isEmpty()) return
        val (bx, bz) = spawns[sectorIdx.coerceIn(0, spawns.lastIndex)]
        val sx = bx + (rng.nextFloat() - 0.5f) * 14f
        val sz = bz + (rng.nextFloat() - 0.5f) * 14f
        val u = spawnUnitInternal(Team.ENEMY, type, sx, sz) ?: return
        val phq = terrain.playerHqPos
        if (type == UnitType.ZOMBIE_RUNNER) {
            // Fast flankers curve toward exposed sides
            val side = if (rng.nextBoolean()) 1f else -1f
            u.targetX = phq.first + side * (16f + rng.nextFloat() * 14f)
            u.targetZ = phq.second - side * (10f + rng.nextFloat() * 12f)
        } else {
            u.targetX = phq.first + (rng.nextFloat() - 0.5f) * 12f
            u.targetZ = phq.second + (rng.nextFloat() - 0.5f) * 12f
        }
    }

    fun refreshZombieTargeting() {
        val phq = terrain.playerHqPos
        for (u in units) {
            if (!u.type.isZombie) continue
            if (u.targetUnitId == null && u.targetBuildingId == null) {
                val tgt = findSmartZombieBuildingTarget(u)
                if (tgt != null) {
                    u.targetX = tgt.x
                    u.targetZ = tgt.z
                } else {
                    u.targetX = phq.first
                    u.targetZ = phq.second
                }
            }
        }
    }

    fun onWaveStarted(wave: Int, hasBoss: Boolean) {
        notificationText = if (hasBoss) "BOSS_WAVE_$wave" else "WAVE_$wave"
        notificationTimer = 4.5f
        pendingCameraShake = maxOf(pendingCameraShake, if (hasBoss) 0.55f else 0.25f)
        onSound(if (hasBoss) SoundEffect.EXPLOSION_BIG else SoundEffect.FLAG_CAPTURE)
    }

    fun awardWaveClearBonus(wave: Int, amount: Int) {
        playerSupplies += amount.toFloat()
        val phq = terrain.playerHqPos
        addPopup(phq.first, terrain.heightAt(phq.first, phq.second) + 5.0f, phq.second, "+$amount", 0xFF56B870)
        onSound(SoundEffect.UPGRADE_DONE)
    }

    // ---- Snapshot Export ----

    @Synchronized
    fun buildRenderSnapshot(): RenderSnapshot {
        return RenderSnapshot(
            campaignId = terrain.campaign.id,
            playerNation = playerNation.id,
            enemyNation = enemyNation.id,
            mapHalfSize = terrain.halfSize,
            timeSec = simTime,
            units = units.map {
                RenderUnit(
                    id = it.id, team = it.team, nationId = it.nation.id, type = it.type,
                    x = it.x, y = terrain.heightAt(it.x, it.z), z = it.z,
                    bodyYaw = it.bodyYaw, turretYaw = it.turretYaw, recoil = it.recoil,
                    hp = it.hp, maxHp = it.maxHp, selected = it.selected,
                    onHighGround = it.onHighGround, hasCommanderAura = it.hasAura,
                    treadPhase = it.treadPhase, hitFlash = it.hitFlash,
                    scale = it.scale, barrelStyle = it.barrelStyle, controlGroup = it.controlGroup
                )
            },
            buildings = buildings.map {
                RenderBuilding(
                    id = it.id, team = it.team, nationId = it.nation.id, type = it.type,
                    x = it.x, y = terrain.heightAt(it.x, it.z), z = it.z,
                    yaw = it.yaw, turretYaw = it.turretYaw, recoil = it.recoil,
                    hp = it.hp, maxHp = it.maxHp, radius = it.radius,
                    selected = it.selected, onHighGround = it.onHighGround, revealed = it.revealed,
                    productionProgress = if (it.productionQueue.isNotEmpty()) (it.productionTimer / it.currentBuildDuration).coerceIn(0f, 1f) else 0f
                )
            },
            flags = flags.map {
                RenderFlag(it.id, it.x, terrain.heightAt(it.x, it.z), it.z, it.owner, it.captureProgress, it.wavePhase)
            },
            projectiles = projectiles.map {
                RenderProjectile(it.x, it.y, it.z, it.vx, it.vy, it.vz, it.isRocket, it.isTracer, it.team)
            },
            planes = planes.map {
                RenderPlane(it.x, it.y, it.z, it.yaw, it.team, terrain.heightAt(it.x, it.z))
            },
            particles = particles.map {
                RenderParticle(it.x, it.y, it.z, it.size, it.alpha, it.r, it.g, it.b, it.kind)
            },
            decals = decals.map {
                val ember = if (it.isCrater && it.maxEmberLife > 0f) (it.emberLife / it.maxEmberLife).coerceIn(0f, 1f) else 0f
                RenderDecal(it.x, it.y, it.z, it.yaw, it.size, it.alpha, it.isCrater, ember)
            },
            props = terrain.props,
            wrecks = wrecks.map {
                RenderWreck(it.x, it.y, it.z, it.yaw, it.tilt, it.scale, (it.life / 55f).coerceIn(0f, 1f))
            },
            muzzleFlashes = muzzleFlashes.map {
                RenderMuzzleFlash(it.x, it.y, it.z, it.yaw, it.length, (it.life / it.maxLife).coerceIn(0f, 1f))
            },
            popups = popups.map {
                RenderPopup(it.x, it.y, it.z, it.text, it.colorHex, (it.life / it.maxLife).coerceIn(0f, 1f))
            },
            placementGhost = activeGhost,
            showTeamColors = showTeamColors,
            airstrikeTargetX = airstrikeMarker?.first,
            airstrikeTargetZ = airstrikeMarker?.second,
            airstrikeTargetY = airstrikeMarker?.let { terrain.heightAt(it.first, it.second) } ?: 0f
        )
    }

    @Synchronized
    fun buildHudSnapshot(): HudSnapshot {
        val selectedUnits = units.filter { it.team == Team.PLAYER && it.selected }
        val selectedBuildings = buildings.filter { it.team == Team.PLAYER && it.selected }
        val factories = buildings.filter { it.team == Team.PLAYER && (it.type == BuildingType.TANK_FACTORY || it.type == BuildingType.BARRACKS) }
        val pHq = buildings.firstOrNull { it.team == Team.PLAYER && it.type == BuildingType.HQ }
        val activeBoss = units.firstOrNull { it.type == UnitType.ZOMBIE_BOSS }
        val maxCap = buildings.filter { it.team == Team.PLAYER }
            .sumOf { GameCatalog.buildingStatsMap[it.type]?.supplyCapBonus ?: 0 }.coerceAtLeast(24)

        val avgHp = if (selectedUnits.isNotEmpty()) {
            selectedUnits.map { it.hp / it.maxHp }.average().toFloat()
        } else if (selectedBuildings.isNotEmpty()) {
            selectedBuildings.map { it.hp / it.maxHp }.average().toFloat()
        } else 0f

        val zombieCount = countAliveZombies()
        val enemyRatio = if (activeBoss != null) {
            (activeBoss.hp / activeBoss.maxHp).coerceIn(0f, 1f)
        } else {
            (1f - (waveController.waveNumber - 1).toFloat() / waveController.totalWaves.toFloat()).coerceIn(0f, 1f)
        }

        return HudSnapshot(
            phase = phase,
            supplies = playerSupplies.toInt(),
            incomePerSec = computeIncomePerSec(Team.PLAYER),
            playerUnitCount = units.count { it.team == Team.PLAYER },
            maxUnits = maxCap,
            enemyUnitCount = zombieCount,
            playerFlags = flags.count { it.owner == Team.PLAYER },
            enemyFlags = flags.count { it.owner == Team.ENEMY },
            totalFlags = flags.size,
            selectedUnitCount = selectedUnits.size,
            selectedBuildingCount = selectedBuildings.size,
            selectedUnitTypes = selectedUnits.map { it.type }.distinct(),
            selectedHpRatio = avgHp,
            selectedHighGroundCount = selectedUnits.count { it.onHighGround },
            selectedAuraCount = selectedUnits.count { it.hasAura },
            selectedPrimaryGroup = selectedUnits.firstOrNull { it.controlGroup >= 0 }?.controlGroup ?: -1,
            upgrades = playerUpgrades,
            specialCooldowns = specialCooldowns,
            elapsedSeconds = simTime,
            aiAdaptationMode = waveController.adaptationLabel,
            stats = BattleStats(
                kills = playerKills,
                losses = playerLosses,
                enemyBuildingsDestroyed = enemyBuildingsDestroyed,
                elapsedSeconds = simTime,
                airstrikesCalled = airstrikesCalled,
                flagsCaptured = flagsCaptured,
                aiAdaptationMode = waveController.adaptationLabel,
                enemyNation = enemyNation.id,
                campaignId = terrain.campaign.id
            ),
            queuedUnits = factories.sumOf { it.productionQueue.size },
            factoryCount = factories.size,
            playerHqHpRatio = pHq?.let { (it.hp / it.maxHp).coerceIn(0f, 1f) } ?: 0f,
            enemyHqHpRatio = enemyRatio,
            hasNotification = notificationText,
            waveNumber = waveController.waveNumber,
            totalWaves = waveController.totalWaves,
            waveTimer = waveController.waveCountdown.coerceAtLeast(0f),
            waveActive = waveController.waveActive,
            waveWarningActive = waveController.warningActive,
            zombiesAlive = zombieCount,
            bossAlive = activeBoss != null
        )
    }

    private fun findClosestEnemyUnit(team: Team, x: Float, z: Float, maxRange: Float): SimUnit? =
        units.filter { it.team != team && dist(it.x, it.z, x, z) <= maxRange }
            .minByOrNull { dist(it.x, it.z, x, z) }

    private fun findClosestEnemyBuilding(team: Team, x: Float, z: Float, maxRange: Float): SimBuilding? =
        buildings.filter { it.team != team && !it.type.isMine && dist(it.x, it.z, x, z) <= maxRange + it.radius }
            .minByOrNull { dist(it.x, it.z, x, z) }

    private fun dist(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }

    private fun angleDelta(current: Float, target: Float): Float {
        var d = (target - current) % (PI.toFloat() * 2f)
        if (d > PI.toFloat()) d -= PI.toFloat() * 2f
        if (d < -PI.toFloat()) d += PI.toFloat() * 2f
        return d
    }

    private fun rotateToward(current: Float, target: Float, maxStep: Float): Float {
        val d = angleDelta(current, target)
        return current + d.coerceIn(-maxStep, maxStep)
    }
}
