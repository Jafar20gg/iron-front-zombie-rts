package com.example.game.data

import androidx.compose.ui.graphics.Color

enum class AppLanguage(val isRtl: Boolean, val code: String) {
    AR(true, "AR"),
    EN(false, "EN")
}

enum class GamePhase {
    LAUNCHER,
    PLAYING,
    PAUSED,
    VICTORY,
    DEFEAT
}

enum class Team {
    PLAYER,
    ENEMY,
    NEUTRAL
}

enum class NationId {
    USA,
    UK,
    FRANCE,
    RUSSIA,
    GERMANY,
    JAPAN,
    HUNGARY,
    ROMANIA,
    CZECHOSLOVAKIA
}

enum class CampaignId {
    NORMANDY,
    KURSK,
    NORTH_AFRICA,
    FINAL_SIEGE
}

enum class AiDifficulty(val incomeMult: Float, val hpMult: Float, val decisionInterval: Float) {
    BEGINNER(0.75f, 0.85f, 3.6f),
    BALANCED(1.05f, 1.0f, 2.2f),
    HARDCORE(1.38f, 1.18f, 1.35f)
}

enum class AiAdaptationMode {
    BALANCED_PUSH,
    ANTI_TANK_WALL,
    ANTI_INFANTRY_BARRAGE,
    SKIRMISH_FLANK,
    SIEGE_COUNTER
}

enum class UnitType(
    val isInfantry: Boolean = false,
    val isArtillery: Boolean = false,
    val isCommander: Boolean = false,
    val isSpecialHeavy: Boolean = false,
    val isScout: Boolean = false,
    val isZombie: Boolean = false
) {
    INFANTRY_AT(isInfantry = true),
    SCOUT_TRUCK(isScout = true),
    LIGHT_TANK,
    MEDIUM_TANK,
    KATYUSHA(isArtillery = true),
    COMMANDER(isCommander = true),
    SPECIAL_HEAVY(isSpecialHeavy = true),
    ZOMBIE_WALKER(isInfantry = true, isZombie = true),
    ZOMBIE_RUNNER(isInfantry = true, isZombie = true),
    ZOMBIE_BRUTE(isZombie = true),
    ZOMBIE_BOSS(isSpecialHeavy = true, isZombie = true)
}

enum class BuildingType(
    val isTurret: Boolean = false,
    val isMine: Boolean = false,
    val isWall: Boolean = false,
    val isGate: Boolean = false
) {
    HQ,
    BARRACKS,
    TANK_FACTORY,
    SUPPLY_DEPOT,
    CONCRETE_WALL(isWall = true),
    SANDBAG_BUNKER(isWall = true),
    ARMORED_GATE(isWall = true, isGate = true),
    WATCHTOWER(isTurret = true),
    MG_TURRET(isTurret = true),
    AT_TURRET(isTurret = true),
    MINEFIELD(isMine = true)
}

enum class UpgradeType {
    ARMOR,
    FIREPOWER,
    ENGINE,
    OPTICS
}

enum class SpecialType {
    AIRSTRIKE,
    SUPPLY_BOOST,
    FIELD_REPAIR
}

enum class TouchMode {
    PAN,
    SELECT,
    MOVE_ATTACK,
    PLACE_BUILDING,
    AIRSTRIKE_TARGET
}

enum class CommandTab {
    UNITS,
    BUILD,
    UPGRADES,
    SPECIALS
}

enum class GraphicsQuality(
    val shadowSize: Int,
    val terrainTexSize: Int,
    val propTexSize: Int,
    val foliageMultiplier: Float,
    val enableBloom: Boolean,
    val enableNormalMaps: Boolean,
    val pcfSamples: Int
) {
    MEDIUM(
        shadowSize = 1024,
        terrainTexSize = 512,
        propTexSize = 256,
        foliageMultiplier = 0.48f,
        enableBloom = false,
        enableNormalMaps = false,
        pcfSamples = 4
    ),
    HIGH(
        shadowSize = 2048,
        terrainTexSize = 1024,
        propTexSize = 512,
        foliageMultiplier = 0.80f,
        enableBloom = true,
        enableNormalMaps = true,
        pcfSamples = 9
    ),
    ULTRA(
        shadowSize = 2048,
        terrainTexSize = 1024,
        propTexSize = 512,
        foliageMultiplier = 1.0f,
        enableBloom = true,
        enableNormalMaps = true,
        pcfSamples = 9
    )
}

data class NationDef(
    val id: NationId,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val glR: Float,
    val glG: Float,
    val glB: Float,
    val specialUnitNameAr: String,
    val specialUnitNameEn: String,
    val specialHpBonus: Float,
    val specialDmgBonus: Float,
    val armorMult: Float = 1f,
    val dmgMult: Float = 1f,
    val speedMult: Float = 1f,
    val incomeMult: Float = 1f,
    val rangeMult: Float = 1f,
    val repairBonus: Float = 1f,
    val splashMult: Float = 1f,
    val specialScale: Float = 1.25f,
    val barrelStyle: Int = 0 // 0=long, 1=heavy box, 2=rocket rack, 3=mortar
) {
    val primaryColor: Color get() = Color(primaryColorHex)
    val secondaryColor: Color get() = Color(secondaryColorHex)
}

data class CampaignDef(
    val id: CampaignId,
    val mapHalfSize: Float,
    val waterLevel: Float,
    val highGroundThreshold: Float,
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val skyColorR: Float,
    val skyColorG: Float,
    val skyColorB: Float,
    val fogColorR: Float,
    val fogColorG: Float,
    val fogColorB: Float,
    val grassColorR: Float,
    val grassColorG: Float,
    val grassColorB: Float,
    val dirtColorR: Float,
    val dirtColorG: Float,
    val dirtColorB: Float,
    val rockColorR: Float,
    val rockColorG: Float,
    val rockColorB: Float,
    val riverColorR: Float,
    val riverColorG: Float,
    val riverColorB: Float,
    val treeDensity: Int,
    val isDesert: Boolean = false
)

data class UnitStats(
    val type: UnitType,
    val cost: Int,
    val buildTime: Float,
    val maxHp: Float,
    val damage: Float,
    val range: Float,
    val fireCooldown: Float,
    val moveSpeed: Float,
    val turnSpeed: Float,
    val splashRadius: Float = 0f,
    val radius: Float = 1.1f,
    val armorClass: Float = 1f,
    val antiTankBonus: Float = 1f
)

data class BuildingStats(
    val type: BuildingType,
    val cost: Int,
    val maxHp: Float,
    val radius: Float,
    val damage: Float = 0f,
    val range: Float = 0f,
    val fireCooldown: Float = 1f,
    val incomePerSec: Float = 0f,
    val supplyCapBonus: Int = 0
)

data class UpgradeState(
    val armorLevel: Int = 1,
    val firepowerLevel: Int = 1,
    val engineLevel: Int = 1,
    val opticsLevel: Int = 1
) {
    fun levelOf(type: UpgradeType): Int = when (type) {
        UpgradeType.ARMOR -> armorLevel
        UpgradeType.FIREPOWER -> firepowerLevel
        UpgradeType.ENGINE -> engineLevel
        UpgradeType.OPTICS -> opticsLevel
    }

    fun costOf(type: UpgradeType): Int {
        val lvl = levelOf(type)
        return if (lvl >= 5) 0 else 110 + (lvl - 1) * 85
    }

    fun upgrade(type: UpgradeType): UpgradeState = when (type) {
        UpgradeType.ARMOR -> copy(armorLevel = (armorLevel + 1).coerceAtMost(5))
        UpgradeType.FIREPOWER -> copy(firepowerLevel = (firepowerLevel + 1).coerceAtMost(5))
        UpgradeType.ENGINE -> copy(engineLevel = (engineLevel + 1).coerceAtMost(5))
        UpgradeType.OPTICS -> copy(opticsLevel = (opticsLevel + 1).coerceAtMost(5))
    }

    val hpMultiplier: Float get() = 1f + (armorLevel - 1) * 0.14f
    val dmgMultiplier: Float get() = 1f + (firepowerLevel - 1) * 0.15f
    val speedMultiplier: Float get() = 1f + (engineLevel - 1) * 0.11f
    val rangeMultiplier: Float get() = 1f + (opticsLevel - 1) * 0.12f
}

data class SpecialCooldowns(
    val airstrike: Float = 0f,
    val supplyBoost: Float = 0f,
    val fieldRepair: Float = 0f,
    val supplyBoostActive: Float = 0f,
    val fieldRepairActive: Float = 0f
) {
    fun remaining(type: SpecialType): Float = when (type) {
        SpecialType.AIRSTRIKE -> airstrike
        SpecialType.SUPPLY_BOOST -> supplyBoost
        SpecialType.FIELD_REPAIR -> fieldRepair
    }
}

data class RenderUnit(
    val id: Int,
    val team: Team,
    val nationId: NationId,
    val type: UnitType,
    val x: Float,
    val y: Float,
    val z: Float,
    val bodyYaw: Float,
    val turretYaw: Float,
    val recoil: Float,
    val hp: Float,
    val maxHp: Float,
    val selected: Boolean,
    val onHighGround: Boolean,
    val hasCommanderAura: Boolean,
    val treadPhase: Float,
    val hitFlash: Float,
    val scale: Float,
    val barrelStyle: Int,
    val controlGroup: Int = -1
)

data class RenderBuilding(
    val id: Int,
    val team: Team,
    val nationId: NationId,
    val type: BuildingType,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val turretYaw: Float,
    val recoil: Float,
    val hp: Float,
    val maxHp: Float,
    val radius: Float,
    val selected: Boolean,
    val onHighGround: Boolean,
    val revealed: Boolean,
    val productionProgress: Float = 0f
)

data class RenderFlag(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val owner: Team,
    val captureProgress: Float, // -1 enemy to +1 player
    val wavePhase: Float
)

data class RenderProjectile(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val isRocket: Boolean,
    val isTracer: Boolean,
    val team: Team
)

data class RenderPlane(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val team: Team,
    val groundY: Float
)

data class RenderParticle(
    val x: Float,
    val y: Float,
    val z: Float,
    val size: Float,
    val alpha: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val kind: Int // 0=smoke, 1=fire, 2=debris, 3=dust, 4=shockwave, 5=muzzle, 6=spark
)

data class RenderDecal(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val size: Float,
    val alpha: Float,
    val isCrater: Boolean,
    val emberStrength: Float = 0f
)

data class RenderProp(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val yaw: Float,
    val kind: Int // 0=pine, 1=palm, 2=bunker, 3=rock, 4=sandbag wall, 5=camo tent, 6=ammo crates, 7=supply truck, 8=trench, 9=barbed wire, 10=oak, 11=rubble, 12=puddle, 13=fence, 14=ruined house, 15=ruined warehouse, 16=concrete block, 17=zombie hive
)

data class GrassInstance(
    val x: Float,
    val y: Float,
    val z: Float,
    val scaleX: Float,
    val scaleY: Float,
    val yaw: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val phase: Float,
    val kind: Int // 0=grass tuft, 1=fern, 2=bush
)

data class RenderWreck(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val tilt: Float,
    val scale: Float,
    val emberStrength: Float
)

data class RenderMuzzleFlash(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val length: Float,
    val alpha: Float
)

data class RenderPopup(
    val x: Float,
    val y: Float,
    val z: Float,
    val text: String,
    val colorHex: Long,
    val alpha: Float
)

data class PlacementGhost(
    val type: BuildingType,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val radius: Float,
    val valid: Boolean
)

data class BattleStats(
    val kills: Int = 0,
    val losses: Int = 0,
    val enemyBuildingsDestroyed: Int = 0,
    val elapsedSeconds: Float = 0f,
    val airstrikesCalled: Int = 0,
    val flagsCaptured: Int = 0,
    val aiAdaptationMode: AiAdaptationMode = AiAdaptationMode.BALANCED_PUSH,
    val enemyNation: NationId = NationId.GERMANY,
    val campaignId: CampaignId = CampaignId.NORMANDY
)

data class CameraState(
    val targetX: Float = 0f,
    val targetZ: Float = 0f,
    val distance: Float = 44f,
    val yaw: Float = 0.78f,
    val pitch: Float = 0.82f,
    val shakeIntensity: Float = 0f
)

data class RenderSnapshot(
    val campaignId: CampaignId,
    val playerNation: NationId,
    val enemyNation: NationId,
    val mapHalfSize: Float,
    val timeSec: Float,
    val units: List<RenderUnit>,
    val buildings: List<RenderBuilding>,
    val flags: List<RenderFlag>,
    val projectiles: List<RenderProjectile>,
    val planes: List<RenderPlane>,
    val particles: List<RenderParticle>,
    val decals: List<RenderDecal>,
    val props: List<RenderProp>,
    val wrecks: List<RenderWreck> = emptyList(),
    val muzzleFlashes: List<RenderMuzzleFlash> = emptyList(),
    val popups: List<RenderPopup>,
    val placementGhost: PlacementGhost?,
    val showTeamColors: Boolean,
    val airstrikeTargetX: Float? = null,
    val airstrikeTargetZ: Float? = null,
    val airstrikeTargetY: Float = 0f
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.LAUNCHER,
    val supplies: Int = 450,
    val incomePerSec: Float = 8f,
    val playerUnitCount: Int = 0,
    val maxUnits: Int = 32,
    val enemyUnitCount: Int = 0,
    val playerFlags: Int = 0,
    val enemyFlags: Int = 0,
    val totalFlags: Int = 3,
    val selectedUnitCount: Int = 0,
    val selectedBuildingCount: Int = 0,
    val selectedUnitTypes: List<UnitType> = emptyList(),
    val selectedHpRatio: Float = 0f,
    val selectedHighGroundCount: Int = 0,
    val selectedAuraCount: Int = 0,
    val selectedPrimaryGroup: Int = -1,
    val upgrades: UpgradeState = UpgradeState(),
    val specialCooldowns: SpecialCooldowns = SpecialCooldowns(),
    val elapsedSeconds: Float = 0f,
    val aiAdaptationMode: AiAdaptationMode = AiAdaptationMode.BALANCED_PUSH,
    val stats: BattleStats = BattleStats(),
    val queuedUnits: Int = 0,
    val factoryCount: Int = 1,
    val playerHqHpRatio: Float = 1f,
    val enemyHqHpRatio: Float = 1f,
    val hasNotification: String? = null,
    val waveNumber: Int = 1,
    val totalWaves: Int = 8,
    val waveTimer: Float = 0f,
    val waveActive: Boolean = false,
    val waveWarningActive: Boolean = false,
    val zombiesAlive: Int = 0,
    val bossAlive: Boolean = false
)

data class ProjectedItem(
    val screenX: Float,
    val screenY: Float,
    val hpRatio: Float,
    val team: Team,
    val unitType: UnitType?,
    val buildingType: BuildingType?,
    val selected: Boolean,
    val onHighGround: Boolean,
    val hasAura: Boolean,
    val controlGroup: Int = -1,
    val isFlag: Boolean = false,
    val flagProgress: Float = 0f,
    val popupText: String? = null,
    val popupColorHex: Long = 0L,
    val popupAlpha: Float = 1f
)

data class GameSettings(
    val language: AppLanguage = AppLanguage.AR,
    val muted: Boolean = false,
    val showTeamColors: Boolean = true,
    val showHpBars: Boolean = true,
    val showUnitIcons: Boolean = true,
    val minimapZoomed: Boolean = false,
    val actionCamera: Boolean = false,
    val edgeScroll: Boolean = false,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH
)

enum class SoundEffect {
    CANNON,
    HEAVY_CANNON,
    MG_BURST,
    ROCKET_WHOOSH,
    EXPLOSION_SMALL,
    EXPLOSION_BIG,
    PLANE_FLYBY,
    UI_CLICK,
    ORDER_MOVE,
    BUILD_PLACE,
    FLAG_CAPTURE,
    UPGRADE_DONE,
    VICTORY,
    DEFEAT
}
