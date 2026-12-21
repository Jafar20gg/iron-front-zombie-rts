package com.example.game.data

object GameCatalog {

    val nations: List<NationDef> = listOf(
        NationDef(
            id = NationId.USA,
            primaryColorHex = 0xFF4A78C2,
            secondaryColorHex = 0xFFE6EDF7,
            glR = 0.28f, glG = 0.45f, glB = 0.68f,
            specialUnitNameAr = "تي-29 الثقيلة",
            specialUnitNameEn = "T29 Heavy",
            specialHpBonus = 1.25f, specialDmgBonus = 1.25f,
            incomeMult = 1.12f, armorMult = 1.04f,
            specialScale = 1.32f, barrelStyle = 0
        ),
        NationDef(
            id = NationId.UK,
            primaryColorHex = 0xFF4E8C5B,
            secondaryColorHex = 0xFFD9C382,
            glR = 0.30f, glG = 0.52f, glB = 0.35f,
            specialUnitNameAr = "تشرشل",
            specialUnitNameEn = "Churchill",
            specialHpBonus = 1.45f, specialDmgBonus = 1.08f,
            armorMult = 1.14f, repairBonus = 1.25f,
            specialScale = 1.30f, barrelStyle = 1
        ),
        NationDef(
            id = NationId.FRANCE,
            primaryColorHex = 0xFF3E6CB5,
            secondaryColorHex = 0xFFD64C47,
            glR = 0.24f, glG = 0.42f, glB = 0.68f,
            specialUnitNameAr = "ليوبارد",
            specialUnitNameEn = "Leopard",
            specialHpBonus = 1.15f, specialDmgBonus = 1.22f,
            speedMult = 1.12f, rangeMult = 1.08f,
            specialScale = 1.26f, barrelStyle = 0
        ),
        NationDef(
            id = NationId.RUSSIA,
            primaryColorHex = 0xFFC44238,
            secondaryColorHex = 0xFFE5A93C,
            glR = 0.68f, glG = 0.27f, glB = 0.23f,
            specialUnitNameAr = "آي إس-2",
            specialUnitNameEn = "IS-2",
            specialHpBonus = 1.30f, specialDmgBonus = 1.30f,
            dmgMult = 1.10f, splashMult = 1.18f,
            specialScale = 1.34f, barrelStyle = 0
        ),
        NationDef(
            id = NationId.GERMANY,
            primaryColorHex = 0xFF6B737A,
            secondaryColorHex = 0xFFE5A93C,
            glR = 0.38f, glG = 0.41f, glB = 0.44f,
            specialUnitNameAr = "ماوس",
            specialUnitNameEn = "Maus",
            specialHpBonus = 1.65f, specialDmgBonus = 1.38f,
            armorMult = 1.16f, dmgMult = 1.08f, speedMult = 0.94f,
            specialScale = 1.48f, barrelStyle = 1
        ),
        NationDef(
            id = NationId.JAPAN,
            primaryColorHex = 0xFFD95A42,
            secondaryColorHex = 0xFFF4EDE0,
            glR = 0.72f, glG = 0.33f, glB = 0.25f,
            specialUnitNameAr = "ستورم تايغر",
            specialUnitNameEn = "Sturmtiger",
            specialHpBonus = 1.28f, specialDmgBonus = 1.50f,
            splashMult = 1.35f, speedMult = 1.06f,
            specialScale = 1.34f, barrelStyle = 3
        ),
        NationDef(
            id = NationId.HUNGARY,
            primaryColorHex = 0xFF3E8C5B,
            secondaryColorHex = 0xFFD94B3D,
            glR = 0.26f, glG = 0.50f, glB = 0.36f,
            specialUnitNameAr = "غيبارد",
            specialUnitNameEn = "Gepard",
            specialHpBonus = 1.18f, specialDmgBonus = 1.20f,
            rangeMult = 1.12f, speedMult = 1.08f,
            specialScale = 1.26f, barrelStyle = 0
        ),
        NationDef(
            id = NationId.ROMANIA,
            primaryColorHex = 0xFFE5A93C,
            secondaryColorHex = 0xFF3D69B2,
            glR = 0.74f, glG = 0.57f, glB = 0.23f,
            specialUnitNameAr = "كاتيوشا الثقيلة",
            specialUnitNameEn = "Katyusha",
            specialHpBonus = 1.05f, specialDmgBonus = 1.45f,
            splashMult = 1.40f, incomeMult = 1.08f,
            specialScale = 1.26f, barrelStyle = 2
        ),
        NationDef(
            id = NationId.CZECHOSLOVAKIA,
            primaryColorHex = 0xFF3D8FA6,
            secondaryColorHex = 0xFFD94B3D,
            glR = 0.24f, glG = 0.52f, glB = 0.60f,
            specialUnitNameAr = "ليوبارد",
            specialUnitNameEn = "Leopard",
            specialHpBonus = 1.22f, specialDmgBonus = 1.24f,
            armorMult = 1.08f, rangeMult = 1.10f,
            specialScale = 1.28f, barrelStyle = 0
        )
    )

    fun nationById(id: NationId): NationDef = nations.first { it.id == id }

    fun defaultEnemyFor(player: NationId, campaign: CampaignId): NationId = when (campaign) {
        CampaignId.NORMANDY -> if (player == NationId.GERMANY) NationId.USA else NationId.GERMANY
        CampaignId.KURSK -> if (player == NationId.GERMANY) NationId.RUSSIA else NationId.GERMANY
        CampaignId.NORTH_AFRICA -> if (player == NationId.UK) NationId.GERMANY else if (player == NationId.GERMANY) NationId.UK else NationId.JAPAN
        CampaignId.FINAL_SIEGE -> if (player == NationId.RUSSIA) NationId.GERMANY else NationId.RUSSIA
    }

    val campaigns: List<CampaignDef> = listOf(
        CampaignDef(
            id = CampaignId.NORMANDY,
            mapHalfSize = 160f,
            waterLevel = -0.35f,
            highGroundThreshold = 2.65f,
            sunDirX = 0.72f, sunDirY = 0.48f, sunDirZ = 0.46f,
            skyColorR = 0.72f, skyColorG = 0.74f, skyColorB = 0.65f,
            fogColorR = 0.76f, fogColorG = 0.72f, fogColorB = 0.58f,
            grassColorR = 0.42f, grassColorG = 0.46f, grassColorB = 0.22f,
            dirtColorR = 0.62f, dirtColorG = 0.52f, dirtColorB = 0.36f,
            rockColorR = 0.50f, rockColorG = 0.48f, rockColorB = 0.44f,
            riverColorR = 0.22f, riverColorG = 0.36f, riverColorB = 0.42f,
            treeDensity = 240
        ),
        CampaignDef(
            id = CampaignId.KURSK,
            mapHalfSize = 170f,
            waterLevel = -0.6f,
            highGroundThreshold = 2.55f,
            sunDirX = 0.76f, sunDirY = 0.52f, sunDirZ = 0.34f,
            skyColorR = 0.76f, skyColorG = 0.74f, skyColorB = 0.62f,
            fogColorR = 0.78f, fogColorG = 0.73f, fogColorB = 0.56f,
            grassColorR = 0.48f, grassColorG = 0.49f, grassColorB = 0.23f,
            dirtColorR = 0.60f, dirtColorG = 0.49f, dirtColorB = 0.31f,
            rockColorR = 0.52f, rockColorG = 0.48f, rockColorB = 0.41f,
            riverColorR = 0.23f, riverColorG = 0.36f, riverColorB = 0.40f,
            treeDensity = 200
        ),
        CampaignDef(
            id = CampaignId.NORTH_AFRICA,
            mapHalfSize = 165f,
            waterLevel = -0.9f,
            highGroundThreshold = 2.85f,
            sunDirX = 0.68f, sunDirY = 0.64f, sunDirZ = -0.34f,
            skyColorR = 0.84f, skyColorG = 0.76f, skyColorB = 0.58f,
            fogColorR = 0.83f, fogColorG = 0.72f, fogColorB = 0.52f,
            grassColorR = 0.74f, grassColorG = 0.61f, grassColorB = 0.38f,
            dirtColorR = 0.63f, dirtColorG = 0.48f, dirtColorB = 0.28f,
            rockColorR = 0.56f, rockColorG = 0.43f, rockColorB = 0.31f,
            riverColorR = 0.24f, riverColorG = 0.44f, riverColorB = 0.48f,
            treeDensity = 110,
            isDesert = true
        ),
        CampaignDef(
            id = CampaignId.FINAL_SIEGE,
            mapHalfSize = 165f,
            waterLevel = -0.45f,
            highGroundThreshold = 2.95f,
            sunDirX = 0.78f, sunDirY = 0.42f, sunDirZ = 0.42f,
            skyColorR = 0.68f, skyColorG = 0.62f, skyColorB = 0.54f,
            fogColorR = 0.70f, fogColorG = 0.62f, fogColorB = 0.50f,
            grassColorR = 0.37f, grassColorG = 0.40f, grassColorB = 0.22f,
            dirtColorR = 0.52f, dirtColorG = 0.44f, dirtColorB = 0.32f,
            rockColorR = 0.46f, rockColorG = 0.44f, rockColorB = 0.40f,
            riverColorR = 0.18f, riverColorG = 0.30f, riverColorB = 0.36f,
            treeDensity = 220
        )
    )

    fun campaignById(id: CampaignId): CampaignDef = campaigns.first { it.id == id }

    val unitStatsMap: Map<UnitType, UnitStats> = mapOf(
        UnitType.INFANTRY_AT to UnitStats(
            type = UnitType.INFANTRY_AT,
            cost = 60, buildTime = 2.2f, maxHp = 95f, damage = 24f,
            range = 10.5f, fireCooldown = 1.25f, moveSpeed = 3.8f, turnSpeed = 5.5f,
            radius = 0.7f, antiTankBonus = 1.45f
        ),
        UnitType.SCOUT_TRUCK to UnitStats(
            type = UnitType.SCOUT_TRUCK,
            cost = 80, buildTime = 2.6f, maxHp = 125f, damage = 11f,
            range = 11.5f, fireCooldown = 0.42f, moveSpeed = 6.9f, turnSpeed = 5.0f,
            radius = 0.95f
        ),
        UnitType.LIGHT_TANK to UnitStats(
            type = UnitType.LIGHT_TANK,
            cost = 125, buildTime = 3.5f, maxHp = 230f, damage = 30f,
            range = 13.0f, fireCooldown = 1.35f, moveSpeed = 5.1f, turnSpeed = 3.5f,
            radius = 1.15f
        ),
        UnitType.MEDIUM_TANK to UnitStats(
            type = UnitType.MEDIUM_TANK,
            cost = 195, buildTime = 4.6f, maxHp = 380f, damage = 48f,
            range = 14.5f, fireCooldown = 1.65f, moveSpeed = 3.9f, turnSpeed = 2.6f,
            radius = 1.35f
        ),
        UnitType.KATYUSHA to UnitStats(
            type = UnitType.KATYUSHA,
            cost = 240, buildTime = 5.4f, maxHp = 190f, damage = 58f,
            range = 24.0f, fireCooldown = 3.8f, moveSpeed = 3.5f, turnSpeed = 2.4f,
            splashRadius = 4.8f, radius = 1.3f
        ),
        UnitType.COMMANDER to UnitStats(
            type = UnitType.COMMANDER,
            cost = 210, buildTime = 4.8f, maxHp = 320f, damage = 26f,
            range = 13.5f, fireCooldown = 1.3f, moveSpeed = 4.5f, turnSpeed = 3.2f,
            radius = 1.25f
        ),
        UnitType.SPECIAL_HEAVY to UnitStats(
            type = UnitType.SPECIAL_HEAVY,
            cost = 340, buildTime = 6.6f, maxHp = 560f, damage = 78f,
            range = 16.5f, fireCooldown = 2.1f, moveSpeed = 3.0f, turnSpeed = 1.9f,
            splashRadius = 2.8f, radius = 1.65f
        ),
        UnitType.ZOMBIE_WALKER to UnitStats(
            type = UnitType.ZOMBIE_WALKER,
            cost = 40, buildTime = 1.0f, maxHp = 82f, damage = 13f,
            range = 2.4f, fireCooldown = 1.05f, moveSpeed = 3.4f, turnSpeed = 6.5f,
            radius = 0.78f, antiTankBonus = 0.75f
        ),
        UnitType.ZOMBIE_RUNNER to UnitStats(
            type = UnitType.ZOMBIE_RUNNER,
            cost = 55, buildTime = 1.0f, maxHp = 62f, damage = 16f,
            range = 2.3f, fireCooldown = 0.72f, moveSpeed = 6.4f, turnSpeed = 8.0f,
            radius = 0.72f, antiTankBonus = 0.85f
        ),
        UnitType.ZOMBIE_BRUTE to UnitStats(
            type = UnitType.ZOMBIE_BRUTE,
            cost = 120, buildTime = 2.0f, maxHp = 420f, damage = 44f,
            range = 3.1f, fireCooldown = 1.45f, moveSpeed = 2.75f, turnSpeed = 4.2f,
            radius = 1.45f, antiTankBonus = 1.25f
        ),
        UnitType.ZOMBIE_BOSS to UnitStats(
            type = UnitType.ZOMBIE_BOSS,
            cost = 400, buildTime = 3.0f, maxHp = 1950f, damage = 96f,
            range = 4.2f, fireCooldown = 1.65f, moveSpeed = 2.45f, turnSpeed = 3.4f,
            splashRadius = 3.2f, radius = 2.15f, antiTankBonus = 1.4f
        )
    )

    val buildingStatsMap: Map<BuildingType, BuildingStats> = mapOf(
        BuildingType.HQ to BuildingStats(
            type = BuildingType.HQ, cost = 0, maxHp = 2400f, radius = 3.6f,
            incomePerSec = 9.0f, supplyCapBonus = 28
        ),
        BuildingType.BARRACKS to BuildingStats(
            type = BuildingType.BARRACKS, cost = 150, maxHp = 680f, radius = 2.5f,
            supplyCapBonus = 12
        ),
        BuildingType.TANK_FACTORY to BuildingStats(
            type = BuildingType.TANK_FACTORY, cost = 260, maxHp = 950f, radius = 2.9f,
            supplyCapBonus = 10
        ),
        BuildingType.SUPPLY_DEPOT to BuildingStats(
            type = BuildingType.SUPPLY_DEPOT, cost = 160, maxHp = 520f, radius = 2.1f,
            incomePerSec = 5.5f, supplyCapBonus = 6
        ),
        BuildingType.CONCRETE_WALL to BuildingStats(
            type = BuildingType.CONCRETE_WALL, cost = 45, maxHp = 760f, radius = 2.0f
        ),
        BuildingType.SANDBAG_BUNKER to BuildingStats(
            type = BuildingType.SANDBAG_BUNKER, cost = 35, maxHp = 440f, radius = 1.8f
        ),
        BuildingType.ARMORED_GATE to BuildingStats(
            type = BuildingType.ARMORED_GATE, cost = 95, maxHp = 920f, radius = 2.2f
        ),
        BuildingType.WATCHTOWER to BuildingStats(
            type = BuildingType.WATCHTOWER, cost = 175, maxHp = 520f, radius = 1.55f,
            damage = 28f, range = 24.5f, fireCooldown = 0.62f
        ),
        BuildingType.MG_TURRET to BuildingStats(
            type = BuildingType.MG_TURRET, cost = 115, maxHp = 380f, radius = 1.4f,
            damage = 16f, range = 16.5f, fireCooldown = 0.30f
        ),
        BuildingType.AT_TURRET to BuildingStats(
            type = BuildingType.AT_TURRET, cost = 185, maxHp = 490f, radius = 1.5f,
            damage = 68f, range = 19.5f, fireCooldown = 1.65f
        ),
        BuildingType.MINEFIELD to BuildingStats(
            type = BuildingType.MINEFIELD, cost = 60, maxHp = 80f, radius = 1.8f,
            damage = 185f, range = 2.5f, fireCooldown = 0.1f
        )
    )

    fun specialCost(type: SpecialType): Int = when (type) {
        SpecialType.AIRSTRIKE -> 220
        SpecialType.SUPPLY_BOOST -> 130
        SpecialType.FIELD_REPAIR -> 150
    }

    fun specialCooldown(type: SpecialType): Float = when (type) {
        SpecialType.AIRSTRIKE -> 38f
        SpecialType.SUPPLY_BOOST -> 32f
        SpecialType.FIELD_REPAIR -> 28f
    }

    val buildableBuildings: List<BuildingType> = listOf(
        BuildingType.CONCRETE_WALL,
        BuildingType.SANDBAG_BUNKER,
        BuildingType.ARMORED_GATE,
        BuildingType.WATCHTOWER,
        BuildingType.MG_TURRET,
        BuildingType.AT_TURRET,
        BuildingType.BARRACKS,
        BuildingType.TANK_FACTORY,
        BuildingType.SUPPLY_DEPOT,
        BuildingType.MINEFIELD
    )

    val buildableUnits: List<UnitType> = listOf(
        UnitType.INFANTRY_AT,
        UnitType.SCOUT_TRUCK,
        UnitType.LIGHT_TANK,
        UnitType.MEDIUM_TANK,
        UnitType.KATYUSHA,
        UnitType.COMMANDER,
        UnitType.SPECIAL_HEAVY
    )

    const val COMMANDER_AURA_RADIUS = 10.5f
    const val COMMANDER_DMG_BUFF = 1.22f
    const val COMMANDER_ARMOR_BUFF = 1.15f
    const val HIGH_GROUND_RANGE_BONUS = 1.20f
    const val HIGH_GROUND_DEFENSE_BONUS = 0.85f // 15% damage reduction
}
