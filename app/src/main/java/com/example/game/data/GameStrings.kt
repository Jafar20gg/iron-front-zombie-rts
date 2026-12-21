package com.example.game.data

object GameStrings {

    fun appTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "صراع الفولاذ" else "IRON FRONT"

    fun appSubtitle(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "معركة دبابات استراتيجية ثلاثية الأبعاد" else "3D WWII Armored Strategy"

    fun deploy(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "ابدأ المعركة" else "DEPLOY"

    fun chooseNation(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "اختر الدولة" else "NATION"

    fun chooseCampaign(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "الحملة / الخريطة" else "CAMPAIGN"

    fun chooseDifficulty(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "ذكاء العدو" else "AI DIFFICULTY"

    fun nationName(id: NationId, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (id) {
            NationId.USA -> "أمريكا"
            NationId.UK -> "بريطانيا"
            NationId.FRANCE -> "فرنسا"
            NationId.RUSSIA -> "روسيا"
            NationId.GERMANY -> "ألمانيا"
            NationId.JAPAN -> "اليابان"
            NationId.HUNGARY -> "المجر"
            NationId.ROMANIA -> "رومانيا"
            NationId.CZECHOSLOVAKIA -> "تشيكوسلوفاكيا"
        }
        AppLanguage.EN -> when (id) {
            NationId.USA -> "USA"
            NationId.UK -> "UK"
            NationId.FRANCE -> "France"
            NationId.RUSSIA -> "Russia"
            NationId.GERMANY -> "Germany"
            NationId.JAPAN -> "Japan"
            NationId.HUNGARY -> "Hungary"
            NationId.ROMANIA -> "Romania"
            NationId.CZECHOSLOVAKIA -> "Czechoslovakia"
        }
    }

    fun nationBonus(id: NationId, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (id) {
            NationId.USA -> "+12% موارد | +4% درع"
            NationId.UK -> "+14% درع | +25% إصلاح"
            NationId.FRANCE -> "+12% سرعة | +8% مدى"
            NationId.RUSSIA -> "+10% قوة | +18% انفجار"
            NationId.GERMANY -> "+16% درع | +8% قوة"
            NationId.JAPAN -> "+35% انفجار | +6% سرعة"
            NationId.HUNGARY -> "+12% مدى | +8% سرعة"
            NationId.ROMANIA -> "+40% انفجار | +8% موارد"
            NationId.CZECHOSLOVAKIA -> "+8% درع | +10% مدى"
        }
        AppLanguage.EN -> when (id) {
            NationId.USA -> "+12% Income | +4% Armor"
            NationId.UK -> "+14% Armor | +25% Repair"
            NationId.FRANCE -> "+12% Speed | +8% Range"
            NationId.RUSSIA -> "+10% Fire | +18% Splash"
            NationId.GERMANY -> "+16% Armor | +8% Fire"
            NationId.JAPAN -> "+35% Splash | +6% Speed"
            NationId.HUNGARY -> "+12% Range | +8% Speed"
            NationId.ROMANIA -> "+40% Splash | +8% Income"
            NationId.CZECHOSLOVAKIA -> "+8% Armor | +10% Range"
        }
    }

    fun specialUnitName(nation: NationDef, lang: AppLanguage): String =
        if (lang == AppLanguage.AR) nation.specialUnitNameAr else nation.specialUnitNameEn

    fun campaignName(id: CampaignId, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (id) {
            CampaignId.NORMANDY -> "نورماندي"
            CampaignId.KURSK -> "كورسك"
            CampaignId.NORTH_AFRICA -> "شمال أفريقيا"
            CampaignId.FINAL_SIEGE -> "الحصار الأخير"
        }
        AppLanguage.EN -> when (id) {
            CampaignId.NORMANDY -> "Normandy"
            CampaignId.KURSK -> "Kursk"
            CampaignId.NORTH_AFRICA -> "North Africa"
            CampaignId.FINAL_SIEGE -> "Final Siege"
        }
    }

    fun campaignDesc(id: CampaignId, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (id) {
            CampaignId.NORMANDY -> "تلال ساحلية وجسور محصنة"
            CampaignId.KURSK -> "سهول مفتوحة لمعارك الدبابات"
            CampaignId.NORTH_AFRICA -> "هضاب صحراوية وممرات رملية"
            CampaignId.FINAL_SIEGE -> "معاقل مرتفعة ومعركة حاسمة"
        }
        AppLanguage.EN -> when (id) {
            CampaignId.NORMANDY -> "Coastal hills & river bridges"
            CampaignId.KURSK -> "Open armored tank plains"
            CampaignId.NORTH_AFRICA -> "Desert plateaus & ridges"
            CampaignId.FINAL_SIEGE -> "Elevated stronghold siege"
        }
    }

    fun difficultyName(diff: AiDifficulty, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (diff) {
            AiDifficulty.BEGINNER -> "مبتدئ"
            AiDifficulty.BALANCED -> "متوازن ذكي"
            AiDifficulty.HARDCORE -> "قائد محترف"
        }
        AppLanguage.EN -> when (diff) {
            AiDifficulty.BEGINNER -> "Beginner"
            AiDifficulty.BALANCED -> "Smart Balanced"
            AiDifficulty.HARDCORE -> "Hardcore"
        }
    }

    fun adaptationModeName(mode: AiAdaptationMode, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (mode) {
            AiAdaptationMode.BALANCED_PUSH -> "هجوم متوازن"
            AiAdaptationMode.ANTI_TANK_WALL -> "جدار مضاد للدبابات"
            AiAdaptationMode.ANTI_INFANTRY_BARRAGE -> "قصف مضاد للمشاة"
            AiAdaptationMode.SKIRMISH_FLANK -> "التفاف سريع"
            AiAdaptationMode.SIEGE_COUNTER -> "حصار مضاد"
        }
        AppLanguage.EN -> when (mode) {
            AiAdaptationMode.BALANCED_PUSH -> "Balanced Push"
            AiAdaptationMode.ANTI_TANK_WALL -> "Anti-Tank Wall"
            AiAdaptationMode.ANTI_INFANTRY_BARRAGE -> "Anti-Infantry Barrage"
            AiAdaptationMode.SKIRMISH_FLANK -> "Skirmish Flank"
            AiAdaptationMode.SIEGE_COUNTER -> "Siege Counter"
        }
    }

    fun unitName(type: UnitType, nation: NationDef, lang: AppLanguage): String = when (type) {
        UnitType.INFANTRY_AT -> if (lang == AppLanguage.AR) "مشاة م.د" else "AT Infantry"
        UnitType.SCOUT_TRUCK -> if (lang == AppLanguage.AR) "شاحنة استطلاع" else "Scout Truck"
        UnitType.LIGHT_TANK -> if (lang == AppLanguage.AR) "دبابة خفيفة" else "Light Tank"
        UnitType.MEDIUM_TANK -> if (lang == AppLanguage.AR) "دبابة متوسطة" else "Medium Tank"
        UnitType.KATYUSHA -> if (lang == AppLanguage.AR) "كاتيوشا" else "Katyusha"
        UnitType.COMMANDER -> if (lang == AppLanguage.AR) "عربة قيادة" else "Commander"
        UnitType.SPECIAL_HEAVY -> specialUnitName(nation, lang)
        UnitType.ZOMBIE_WALKER -> if (lang == AppLanguage.AR) "زومبي زاحف" else "Walker"
        UnitType.ZOMBIE_RUNNER -> if (lang == AppLanguage.AR) "زومبي راكض" else "Runner"
        UnitType.ZOMBIE_BRUTE -> if (lang == AppLanguage.AR) "وحش مدرع" else "Armored Brute"
        UnitType.ZOMBIE_BOSS -> if (lang == AppLanguage.AR) "زعيم طافر" else "Mutant Boss"
    }

    fun buildingName(type: BuildingType, lang: AppLanguage): String = when (type) {
        BuildingType.HQ -> if (lang == AppLanguage.AR) "القيادة" else "HQ"
        BuildingType.BARRACKS -> if (lang == AppLanguage.AR) "ثكنة مشاة" else "Barracks"
        BuildingType.TANK_FACTORY -> if (lang == AppLanguage.AR) "مصنع دبابات" else "Tank Factory"
        BuildingType.SUPPLY_DEPOT -> if (lang == AppLanguage.AR) "مستودع إمداد" else "Supply Depot"
        BuildingType.CONCRETE_WALL -> if (lang == AppLanguage.AR) "ساتر خرساني" else "Concrete Wall"
        BuildingType.SANDBAG_BUNKER -> if (lang == AppLanguage.AR) "سواتر رملية" else "Sandbag Bunker"
        BuildingType.ARMORED_GATE -> if (lang == AppLanguage.AR) "بوابة قاعدة" else "Armored Gate"
        BuildingType.WATCHTOWER -> if (lang == AppLanguage.AR) "برج مراقبة" else "Watchtower"
        BuildingType.MG_TURRET -> if (lang == AppLanguage.AR) "برج رشاش" else "MG Turret"
        BuildingType.AT_TURRET -> if (lang == AppLanguage.AR) "مدفع ثقيل" else "Heavy Cannon"
        BuildingType.MINEFIELD -> if (lang == AppLanguage.AR) "حقل ألغام" else "Minefield"
    }

    fun upgradeName(type: UpgradeType, lang: AppLanguage): String = when (type) {
        UpgradeType.ARMOR -> if (lang == AppLanguage.AR) "الدروع" else "Armor"
        UpgradeType.FIREPOWER -> if (lang == AppLanguage.AR) "النيران" else "Firepower"
        UpgradeType.ENGINE -> if (lang == AppLanguage.AR) "المحركات" else "Engines"
        UpgradeType.OPTICS -> if (lang == AppLanguage.AR) "المناظير" else "Optics"
    }

    fun specialName(type: SpecialType, lang: AppLanguage): String = when (type) {
        SpecialType.AIRSTRIKE -> if (lang == AppLanguage.AR) "غارة جوية" else "Airstrike"
        SpecialType.SUPPLY_BOOST -> if (lang == AppLanguage.AR) "دفعة إمداد" else "Supply Boost"
        SpecialType.FIELD_REPAIR -> if (lang == AppLanguage.AR) "إصلاح ميداني" else "Field Repair"
    }

    fun tabName(tab: CommandTab, lang: AppLanguage): String = when (tab) {
        CommandTab.UNITS -> if (lang == AppLanguage.AR) "وحدات" else "Units"
        CommandTab.BUILD -> if (lang == AppLanguage.AR) "بناء" else "Build"
        CommandTab.UPGRADES -> if (lang == AppLanguage.AR) "تطوير" else "Tech"
        CommandTab.SPECIALS -> if (lang == AppLanguage.AR) "ضربات" else "Ops"
    }

    fun modeLabel(mode: TouchMode, lang: AppLanguage): String = when (mode) {
        TouchMode.PAN -> if (lang == AppLanguage.AR) "تحريك" else "Pan"
        TouchMode.SELECT -> if (lang == AppLanguage.AR) "تحديد" else "Select"
        TouchMode.MOVE_ATTACK -> if (lang == AppLanguage.AR) "هجوم/تحرك" else "Move/Atk"
        TouchMode.PLACE_BUILDING -> if (lang == AppLanguage.AR) "تثبيت مبنى" else "Place"
        TouchMode.AIRSTRIKE_TARGET -> if (lang == AppLanguage.AR) "هدف الغارة" else "Strike"
    }

    fun centerHq(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "مركز القيادة" else "Center HQ"

    fun edgeScroll(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تمرير الحافة" else "Edge Scroll"

    fun highGroundBadge(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "مرتفع +20% مدى" else "High +20% RNG"

    fun pauseTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "الإعدادات والتحكم" else "SETTINGS & CONTROLS"

    fun resume(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "متابعة" else "Resume"

    fun restart(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "إعادة المعركة" else "Restart"

    fun backToMenu(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "القائمة الرئيسية" else "Main Menu"

    fun actionCamera(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "كاميرا الأكشن" else "Action Cam"

    fun teamColors(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "ألوان الفرق" else "Team Colors"

    fun hpBars(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "أشرطة الصحة" else "HP Bars"

    fun unitIcons(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "أيقونات الوحدات" else "Class Icons"

    fun minimapZoom(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تكبير الخريطة" else "Minimap Zoom"

    fun rotate(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تدوير" else "Rotate"

    fun cancel(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "إلغاء" else "Cancel"

    fun stop(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "توقف" else "Stop"

    fun victory(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "انتصار ساحق!" else "VICTORY!"

    fun defeat(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "هزيمة!" else "DEFEAT"

    fun nextMission(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "المهمة التالية" else "Next Mission"

    fun kills(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تدمير العدو" else "Kills"

    fun losses(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "الخسائر" else "Losses"

    fun time(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "مدة المعركة" else "Duration"

    fun airstrikes(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "الغارات الجوية" else "Airstrikes"

    fun flagsCaptured(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "الأعلام المحررة" else "Flags Captured"

    fun aiMode(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تكيّف العدو" else "AI Adaptation"

    fun controlsLegend(lang: AppLanguage): List<Pair<String, String>> =
        if (lang == AppLanguage.AR) listOf(
            "WASD / الأسهم" to "تحريك الكاميرا",
            "Q / E / Del / PgDn" to "تدوير الكاميرا",
            "Space + سحب / عجلة" to "تحريك / تقريب للماوس",
            "0-9 / Ctrl+0-9" to "اختيار / حفظ مجموعة",
            "Space" to "تدوير المبنى قبل البناء",
            "Backspace / Enter" to "إلغاء التحديد / إيقاف",
            "C / H / U" to "الألوان / الصحة / الأيقونات",
            "M / T" to "تكبير الخريطة / كاميرا الأكشن"
        ) else listOf(
            "WASD / Arrows" to "Pan battlefield camera",
            "Q / E / Del / PgDn" to "Rotate camera",
            "Space + Drag / Scroll" to "Pan / Zoom to cursor",
            "0-9 / Ctrl+0-9" to "Select / save squad group",
            "Space" to "Rotate building ghost",
            "Backspace / Enter" to "Clear selection / Stop",
            "C / H / U" to "Colors / HP bars / Icons",
            "M / T" to "Minimap zoom / Action Cam"
        )

    fun noSelectionHint(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "اسحب للتحديد أو اضغط على وحدة" else "Drag to box-select or tap unit"

    fun signInWithGoogle(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تسجيل الدخول عبر Google" else "Sign in with Google"

    fun authHeadline(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "غرفة عمليات القائد" else "COMMANDER ACCESS"

    fun authDescription(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "سجّل دخولك لحفظ سجل المعارك وإعداداتك ومزامنتها عبر السحابة." else "Sign in to save your battle record, commander stats, and preferences to the cloud."

    fun signOutLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تسجيل الخروج" else "Sign Out"

    fun battleHistory(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "سجل المعارك" else "Battle Log"

    fun cloudSynced(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تم حفظ المعركة في السحابة" else "Battle saved to cloud"

    fun totalBattlesLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "المعارك" else "Battles"

    fun totalWinsLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "الانتصارات" else "Wins"

    fun noBattlesYet(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "لا توجد معارك مسجلة بعد. ابدأ أول معركة!" else "No recorded battles yet. Deploy to start your campaign!"

    fun deleteRecord(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "حذف السجل" else "Delete record"

    fun close(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "إغلاق" else "Close"

    fun loadingText(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "جاري التحميل..." else "Loading..."

    fun commanderFallback(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "القائد" else "Commander"

    fun offlineBadge(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "غير متصل" else "Offline"

    fun offlineAuthHint(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "لا يوجد اتصال بالإنترنت. اتصل لتسجيل الدخول أول مرة." else "No internet connection. Connect to sign in for the first time."

    fun savedLocallyQueued(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "حُفظت محلياً — ستُزامَن عند الاتصال" else "Saved locally — will sync when online"

    fun graphicsQualityLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "جودة الرسومات" else "Graphics Quality"

    fun graphicsQualityName(q: GraphicsQuality, lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> when (q) {
            GraphicsQuality.MEDIUM -> "متوسط"
            GraphicsQuality.HIGH -> "عالي"
            GraphicsQuality.ULTRA -> "فائق"
        }
        AppLanguage.EN -> when (q) {
            GraphicsQuality.MEDIUM -> "Medium"
            GraphicsQuality.HIGH -> "High"
            GraphicsQuality.ULTRA -> "Ultra"
        }
    }

    fun crashTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تم رصد خطأ في التشغيل السابق" else "Previous Launch Error Detected"

    fun crashSubtitle(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "انسخ التفاصيل أدناه للمراجعة، أو تابع الدخول إلى اللعبة." else "Copy the error log below for debugging, or continue into the game."

    fun copyError(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "نسخ الخطأ" else "Copy Error"

    fun copiedError(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تم النسخ" else "Copied"

    fun continueToGame(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "متابعة للعبة" else "Continue to Game"

    fun guestCommander(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "وضع محلي" else "Local Play"

    fun offlineLocalModeHint(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "تعمل اللعبة الآن في الوضع المحلي بدون اتصال بالسحابة." else "Playing in local offline mode without cloud sync."

    fun playOffline(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "متابعة بدون تسجيل" else "Continue Offline"

    fun waveWarning(wave: Int, isBoss: Boolean, lang: AppLanguage): String = when {
        isBoss && lang == AppLanguage.AR -> "تحذير! موجة زعيم طافر #$wave قادمة!"
        isBoss -> "WARNING! MUTANT BOSS WAVE #$wave!"
        lang == AppLanguage.AR -> "تحذير! موجة زومبي #$wave تقترب!"
        else -> "ALERT! ZOMBIE WAVE #$wave INCOMING!"
    }

    fun waveActiveLabel(wave: Int, total: Int, zombies: Int, lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "موجة $wave/$total • زومبي: $zombies" else "Wave $wave/$total • Zombies: $zombies"

    fun snapHint(lang: AppLanguage): String =
        if (lang == AppLanguage.AR) "التقاط تلقائي للسواتر والبوابات" else "Auto-snap walls & gates"
}
