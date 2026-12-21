package com.example.game.sim

import com.example.game.data.AiAdaptationMode
import com.example.game.data.AiDifficulty
import com.example.game.data.UnitType
import kotlin.random.Random

class ZombieWaveController(private val difficulty: AiDifficulty) {
    private val rng = Random(System.currentTimeMillis())

    val totalWaves: Int = when (difficulty) {
        AiDifficulty.BEGINNER -> 6
        AiDifficulty.BALANCED -> 8
        AiDifficulty.HARDCORE -> 10
    }

    var waveNumber: Int = 1
        private set
    var waveCountdown: Float = 14f
        private set
    var waveActive: Boolean = false
        private set
    var allWavesCleared: Boolean = false
        private set

    private var pendingSpawns = ArrayDeque<UnitType>()
    private var spawnTickTimer = 0f
    private var orderRefreshTimer = 0f

    val isBossWave: Boolean
        get() = waveNumber % 3 == 0 || waveNumber == totalWaves

    val warningActive: Boolean
        get() = !allWavesCleared && (
            (!waveActive && waveCountdown <= 5.5f) ||
                (waveActive && isBossWave && pendingSpawns.isNotEmpty())
            )

    val adaptationLabel: AiAdaptationMode
        get() = when {
            isBossWave -> AiAdaptationMode.SIEGE_COUNTER
            waveNumber >= 4 -> AiAdaptationMode.SKIRMISH_FLANK
            waveNumber >= 2 -> AiAdaptationMode.ANTI_INFANTRY_BARRAGE
            else -> AiAdaptationMode.BALANCED_PUSH
        }

    fun reset() {
        waveNumber = 1
        waveCountdown = when (difficulty) {
            AiDifficulty.BEGINNER -> 18f
            AiDifficulty.BALANCED -> 14f
            AiDifficulty.HARDCORE -> 11f
        }
        waveActive = false
        allWavesCleared = false
        pendingSpawns.clear()
        spawnTickTimer = 0f
        orderRefreshTimer = 0f
    }

    fun update(dt: Float, sim: RtsSimulation) {
        if (allWavesCleared) return

        if (!waveActive) {
            waveCountdown -= dt
            if (waveCountdown <= 0f) {
                startWave(sim)
            }
            return
        }

        // Gradually spawn queued horde across multiple map edges so FPS stays smooth
        if (pendingSpawns.isNotEmpty()) {
            spawnTickTimer -= dt
            if (spawnTickTimer <= 0f && sim.countAliveZombies() < MAX_ALIVE_ZOMBIES) {
                val type = pendingSpawns.removeFirst()
                val spawnIdx = rng.nextInt(sim.terrain.zombieSpawnPositions.size.coerceAtLeast(1))
                sim.spawnZombieFromSector(type, spawnIdx)
                spawnTickTimer = when {
                    type == UnitType.ZOMBIE_BOSS -> 1.8f
                    type == UnitType.ZOMBIE_RUNNER -> 0.55f
                    else -> 0.72f
                }
            }
        }

        // Periodically redirect idle/roaming zombies toward weak walls, depots, or HQ
        orderRefreshTimer -= dt
        if (orderRefreshTimer <= 0f) {
            orderRefreshTimer = 3.2f
            sim.refreshZombieTargeting()
        }

        // Wave complete when queue is empty and all zombies are defeated
        if (pendingSpawns.isEmpty() && sim.countAliveZombies() == 0) {
            if (waveNumber >= totalWaves) {
                allWavesCleared = true
            } else {
                val clearBonus = 95 + waveNumber * 28
                sim.awardWaveClearBonus(waveNumber, clearBonus)
                waveNumber++
                waveActive = false
                waveCountdown = when (difficulty) {
                    AiDifficulty.BEGINNER -> 22f
                    AiDifficulty.BALANCED -> 18f
                    AiDifficulty.HARDCORE -> 14f
                }
            }
        }
    }

    private fun startWave(sim: RtsSimulation) {
        waveActive = true
        pendingSpawns.clear()
        val diffMult = when (difficulty) {
            AiDifficulty.BEGINNER -> 0.8f
            AiDifficulty.BALANCED -> 1.0f
            AiDifficulty.HARDCORE -> 1.32f
        }
        val walkerCount = ((7 + waveNumber * 4) * diffMult).toInt().coerceIn(6, 36)
        val runnerCount = if (waveNumber >= 2) ((waveNumber * 2.5f) * diffMult).toInt().coerceIn(2, 22) else 0
        val bruteCount = if (waveNumber >= 3) (((waveNumber - 1) * 1.15f) * diffMult).toInt().coerceIn(1, 9) else 0
        val bossCount = when {
            waveNumber == totalWaves -> if (difficulty == AiDifficulty.HARDCORE) 2 else 1
            waveNumber % 3 == 0 -> 1
            else -> 0
        }

        val mix = mutableListOf<UnitType>()
        repeat(walkerCount) { mix.add(UnitType.ZOMBIE_WALKER) }
        repeat(runnerCount) { mix.add(UnitType.ZOMBIE_RUNNER) }
        repeat(bruteCount) { mix.add(UnitType.ZOMBIE_BRUTE) }
        mix.shuffle(rng)
        // Put bosses near the front-middle so players feel the dramatic climax
        repeat(bossCount) {
            val idx = (mix.size / 3).coerceAtMost(mix.size)
            mix.add(idx, UnitType.ZOMBIE_BOSS)
        }
        mix.forEach { pendingSpawns.addLast(it) }
        spawnTickTimer = 0.25f
        orderRefreshTimer = 1.5f
        sim.onWaveStarted(waveNumber, bossCount > 0)
    }

    companion object {
        const val MAX_ALIVE_ZOMBIES = 62
    }
}
