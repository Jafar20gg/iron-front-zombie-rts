package com.example.game.sim

import com.example.game.data.AiAdaptationMode
import com.example.game.data.AiDifficulty
import com.example.game.data.BuildingType
import com.example.game.data.UnitType
import kotlin.random.Random

class AdaptiveAiController(private val difficulty: AiDifficulty) {
    private var decisionTimer = 1.6f
    private var attackWaveTimer = 18f
    private var defenseBuildTimer = 12f
    private var airstrikeTimer = 42f
    private val rng = Random(System.currentTimeMillis())

    var currentAdaptation: AiAdaptationMode = AiAdaptationMode.BALANCED_PUSH
        private set

    private var playerTankHistory = 0f
    private var playerInfantryHistory = 0f
    private var playerArtilleryHistory = 0f
    private var playerScoutHistory = 0f

    fun reset() {
        decisionTimer = 1.5f
        attackWaveTimer = if (difficulty == AiDifficulty.BEGINNER) 24f else if (difficulty == AiDifficulty.BALANCED) 17f else 12f
        defenseBuildTimer = 11f
        airstrikeTimer = if (difficulty == AiDifficulty.HARDCORE) 36f else 54f
        currentAdaptation = AiAdaptationMode.BALANCED_PUSH
        playerTankHistory = 0f
        playerInfantryHistory = 0f
        playerArtilleryHistory = 0f
        playerScoutHistory = 0f
    }

    fun update(dt: Float, sim: RtsSimulation) {
        decisionTimer -= dt
        attackWaveTimer -= dt
        defenseBuildTimer -= dt
        airstrikeTimer -= dt

        if (decisionTimer > 0f) return
        decisionTimer = difficulty.decisionInterval

        // 1. Sample player composition and adapt smoothly
        val counts = sim.getPlayerUnitComposition()
        val heavyAndMed = (counts[UnitType.LIGHT_TANK] ?: 0) +
            (counts[UnitType.MEDIUM_TANK] ?: 0) * 1.4f +
            (counts[UnitType.SPECIAL_HEAVY] ?: 0) * 2.2f
        val inf = (counts[UnitType.INFANTRY_AT] ?: 0).toFloat()
        val arty = (counts[UnitType.KATYUSHA] ?: 0).toFloat()
        val scouts = (counts[UnitType.SCOUT_TRUCK] ?: 0).toFloat()

        playerTankHistory = playerTankHistory * 0.7f + heavyAndMed * 0.3f
        playerInfantryHistory = playerInfantryHistory * 0.7f + inf * 0.3f
        playerArtilleryHistory = playerArtilleryHistory * 0.7f + arty * 0.3f
        playerScoutHistory = playerScoutHistory * 0.7f + scouts * 0.3f

        currentAdaptation = when {
            playerTankHistory >= 5.5f && playerTankHistory > playerInfantryHistory * 1.4f ->
                AiAdaptationMode.ANTI_TANK_WALL
            playerInfantryHistory >= 4.0f ->
                AiAdaptationMode.ANTI_INFANTRY_BARRAGE
            playerArtilleryHistory >= 2.0f ->
                AiAdaptationMode.SKIRMISH_FLANK
            playerScoutHistory >= 3.0f ->
                AiAdaptationMode.SIEGE_COUNTER
            else -> AiAdaptationMode.BALANCED_PUSH
        }

        // 2. Economy & adaptive base construction
        if (defenseBuildTimer <= 0f) {
            defenseBuildTimer = if (difficulty == AiDifficulty.HARDCORE) 9.5f else 15f
            tryBuildAdaptiveStructure(sim)
        }

        // 3. Adaptive upgrades
        sim.tryAiUpgrade()

        // 4. Adaptive unit recruitment
        tryTrainCounterUnit(sim)

        // 5. Tactical orders: capture flags, flank, or push HQ
        if (attackWaveTimer <= 0f) {
            attackWaveTimer = when (difficulty) {
                AiDifficulty.BEGINNER -> 18f
                AiDifficulty.BALANCED -> 13f
                AiDifficulty.HARDCORE -> 9.5f
            }
            sim.issueAiWaveOrders(currentAdaptation)
        }

        // 6. Occasional AI airstrike on balanced/hardcore
        if (difficulty != AiDifficulty.BEGINNER && airstrikeTimer <= 0f) {
            val triggered = sim.tryAiAirstrike()
            airstrikeTimer = if (triggered) {
                if (difficulty == AiDifficulty.HARDCORE) 42f else 62f
            } else {
                8f
            }
        }
    }

    private fun tryBuildAdaptiveStructure(sim: RtsSimulation) {
        val depots = sim.countEnemyBuildings(BuildingType.SUPPLY_DEPOT)
        val factories = sim.countEnemyBuildings(BuildingType.TANK_FACTORY)
        val atTurrets = sim.countEnemyBuildings(BuildingType.AT_TURRET)
        val mgTurrets = sim.countEnemyBuildings(BuildingType.MG_TURRET)

        when {
            depots < 2 -> sim.tryAiBuild(BuildingType.SUPPLY_DEPOT)
            factories < (if (difficulty == AiDifficulty.HARDCORE) 2 else 1) -> sim.tryAiBuild(BuildingType.TANK_FACTORY)
            currentAdaptation == AiAdaptationMode.ANTI_TANK_WALL && atTurrets < 3 -> sim.tryAiBuild(BuildingType.AT_TURRET)
            currentAdaptation == AiAdaptationMode.ANTI_INFANTRY_BARRAGE && mgTurrets < 3 -> sim.tryAiBuild(BuildingType.MG_TURRET)
            atTurrets < 2 -> sim.tryAiBuild(BuildingType.AT_TURRET)
            mgTurrets < 2 -> sim.tryAiBuild(BuildingType.MG_TURRET)
            rng.nextFloat() < 0.35f -> sim.tryAiBuild(BuildingType.MINEFIELD)
        }
    }

    private fun tryTrainCounterUnit(sim: RtsSimulation) {
        val roll = rng.nextFloat()
        val chosen = when (currentAdaptation) {
            AiAdaptationMode.ANTI_TANK_WALL -> when {
                roll < 0.34f -> UnitType.INFANTRY_AT
                roll < 0.56f -> UnitType.SPECIAL_HEAVY
                roll < 0.80f -> UnitType.MEDIUM_TANK
                else -> UnitType.KATYUSHA
            }
            AiAdaptationMode.ANTI_INFANTRY_BARRAGE -> when {
                roll < 0.34f -> UnitType.KATYUSHA
                roll < 0.62f -> UnitType.LIGHT_TANK
                roll < 0.82f -> UnitType.SCOUT_TRUCK
                else -> UnitType.MEDIUM_TANK
            }
            AiAdaptationMode.SKIRMISH_FLANK -> when {
                roll < 0.36f -> UnitType.SCOUT_TRUCK
                roll < 0.66f -> UnitType.LIGHT_TANK
                roll < 0.88f -> UnitType.MEDIUM_TANK
                else -> UnitType.COMMANDER
            }
            AiAdaptationMode.SIEGE_COUNTER -> when {
                roll < 0.34f -> UnitType.MEDIUM_TANK
                roll < 0.56f -> UnitType.SPECIAL_HEAVY
                roll < 0.78f -> UnitType.COMMANDER
                else -> UnitType.INFANTRY_AT
            }
            AiAdaptationMode.BALANCED_PUSH -> when {
                roll < 0.22f -> UnitType.INFANTRY_AT
                roll < 0.36f -> UnitType.SCOUT_TRUCK
                roll < 0.56f -> UnitType.LIGHT_TANK
                roll < 0.76f -> UnitType.MEDIUM_TANK
                roll < 0.88f -> UnitType.KATYUSHA
                roll < 0.94f -> UnitType.COMMANDER
                else -> UnitType.SPECIAL_HEAVY
            }
        }
        sim.tryAiTrainUnit(chosen)
    }
}
