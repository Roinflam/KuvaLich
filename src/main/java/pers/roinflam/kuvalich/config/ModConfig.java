package pers.roinflam.kuvalich.config;

import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec;
import pers.roinflam.kuvalich.module.weapon.MagicDamageClassifier;
import pers.roinflam.kuvalich.loot.OreDropRules;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.item.module.weapon.*;

import java.util.Arrays;
import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 赤毒玄骸模组配置类
 * <p>
 * 管理所有模组配置项，包括赤毒玄骸系统、赤毒武器属性和矿石生成。
 * 使用 Forge 配置规范（ForgeConfigSpec）实现持久化。
 * </p>
 *
 * @author RoinFlam
 */
public final class ModConfig {

    /** 通用配置规范 / Common config spec */
    public static final ForgeConfigSpec COMMON_CONFIG;

    /** 赤毒玄骸系统配置 / Kuva Lich system config */
    public static final KuvaLichConfig KUVA_LICH;

    /** 赤毒武器属性配置 / Kuva weapon attribute config */
    public static final KuvaWeaponConfig KUVA_WEAPON;

    /** 矿石生成配置 / Ore generation config */
    public static final OreGenConfig ORE_GEN;

    static {
        ForgeConfigSpec.Builder COMMON_BUILDER = new ForgeConfigSpec.Builder();

        KUVA_LICH = new KuvaLichConfig(COMMON_BUILDER);
        KUVA_WEAPON = new KuvaWeaponConfig(COMMON_BUILDER);
        ORE_GEN = new OreGenConfig(COMMON_BUILDER);

        COMMON_CONFIG = COMMON_BUILDER.build();
    }

    /**
     * 赤毒玄骸系统配置
     * <p>
     * 包含调试、护盾、物品没收、解密进度、伤害、武器等级、
     * 击杀叠层、实体生成、掉落概率、冒险指南、多槽位装备、三合一等所有子系统配置。
     * </p>
     */
    public static class KuvaLichConfig {

        // ===== 调试 / Debug =====
        public final ForgeConfigSpec.BooleanValue enableDetailedLogging;

        // ===== 护盾系统 / Shield System =====
        public final ForgeConfigSpec.DoubleValue shieldCapMultiplier;

        // ===== 物品没收系统 / Confiscation System =====
        public final ForgeConfigSpec.DoubleValue confiscationChance;
        public final ForgeConfigSpec.IntValue maxConfiscatedItems;
        public final ForgeConfigSpec.IntValue inboxLoginDelayTicks;
        public final ForgeConfigSpec.DoubleValue requiemUltimatumDropChance;
        public final ForgeConfigSpec.DoubleValue firstStrikeMaxMultiplier;

        // ===== 解密进度系统 / Decryption Progress =====
        public final ForgeConfigSpec.IntValue minDecryptionProgress;
        public final ForgeConfigSpec.IntValue maxDecryptionProgress;
        public final ForgeConfigSpec.IntValue firstStage;
        public final ForgeConfigSpec.IntValue secondStage;
        public final ForgeConfigSpec.IntValue thirdStage;
        public final ForgeConfigSpec.DoubleValue masterPotionMultiplier;

        // ===== 怜悯之击 / Mercy =====
        public final ForgeConfigSpec.BooleanValue mercyEnabled;
        public final ForgeConfigSpec.BooleanValue mercyThralls;
        public final ForgeConfigSpec.IntValue mercyDownedSeconds;
        public final ForgeConfigSpec.DoubleValue mercyReach;
        public final ForgeConfigSpec.IntValue mercyResumeFloorSeconds;
        public final ForgeConfigSpec.IntValue oullDropChance;
        // ===== 玄骸护盾 / Lich Shield =====
        public final ForgeConfigSpec.DoubleValue lichShieldRatio;
        public final ForgeConfigSpec.IntValue lichShieldDelaySeconds;
        public final ForgeConfigSpec.DoubleValue lichShieldBrokenDelayMultiplier;
        public final ForgeConfigSpec.DoubleValue lichShieldRegenPercent;

        // ===== 伤害系统 / Damage System =====
        public final ForgeConfigSpec.BooleanValue damageDisplay;
        public final ForgeConfigSpec.BooleanValue enableDamageNumbers;
        /** 是否把短时间内同一只怪身上的多条伤害数字合并成一条（客户端读取） */
        public final ForgeConfigSpec.BooleanValue mergeDamageNumbers;
        /** 合并窗口（毫秒）：从一条数字出现起，这段时间内到来的同组数字并入它 */
        public final ForgeConfigSpec.IntValue mergeDamageWindowMs;
        public final ForgeConfigSpec.DoubleValue damageNumberScale;
        public final ForgeConfigSpec.BooleanValue enableTrueDamage;
        public final ForgeConfigSpec.DoubleValue battleBoost;
        public final ForgeConfigSpec.DoubleValue reducedDamage;
        public final ForgeConfigSpec.DoubleValue increaseDamage;
        public final ForgeConfigSpec.IntValue splashMaxTargets;

        // ===== 元素伤害倍率 / Element Damage Multipliers =====
        public final ForgeConfigSpec.DoubleValue elementFireDamageMultiplier;
        public final ForgeConfigSpec.DoubleValue elementPoisonDamageMultiplier;
        public final ForgeConfigSpec.DoubleValue elementSlashDamageMultiplier;
        public final ForgeConfigSpec.DoubleValue elementGasDamageMultiplier;
        public final ForgeConfigSpec.DoubleValue elementElectricityDamageMultiplier;
        public final ForgeConfigSpec.IntValue electricChainTargets;
        public final ForgeConfigSpec.DoubleValue electricChainRadius;
        public final ForgeConfigSpec.DoubleValue electricChainDamage;
        public final ForgeConfigSpec.DoubleValue elementExplosionDamageMultiplier;

        // ===== 武器等级系统 / Weapon Level System =====
        public final ForgeConfigSpec.IntValue benchmarkLevel;
        public final ForgeConfigSpec.IntValue baseMinimumLevel;
        public final ForgeConfigSpec.IntValue baseMaximumLevel;
        public final ForgeConfigSpec.IntValue minimumLevelCapIncrease;
        public final ForgeConfigSpec.IntValue maximumLevelCapIncrease;
        public final ForgeConfigSpec.IntValue minimumLevel;
        public final ForgeConfigSpec.IntValue maximumLevel;
        public final ForgeConfigSpec.DoubleValue upgradeMultiplier;
        public final ForgeConfigSpec.IntValue upgradeLimit;

        // ===== 模组属性倍率 / Module Attribute Multipliers =====
        public final ForgeConfigSpec.DoubleValue moduleAttributeMultiplier;
        public final ForgeConfigSpec.DoubleValue keyAttributeMultiplier;

        // ===== 塑形块锁定 / Forma Lock =====
        public final ForgeConfigSpec.BooleanValue formaLockEnabled;
        public final ForgeConfigSpec.DoubleValue formaLockChance;

        // ===== 武器击杀叠层 / Weapon Kill Stack =====
        public final ForgeConfigSpec.IntValue weaponStackDecayTicks;
        public final ForgeConfigSpec.IntValue maxStacksBaseDamage;
        public final ForgeConfigSpec.IntValue maxStacksMultishot;
        public final ForgeConfigSpec.IntValue maxStacksMeleeCritMult;
        public final ForgeConfigSpec.IntValue maxStacksTriggerChance;
        public final ForgeConfigSpec.IntValue maxStacksAttackRange;
        public final ForgeConfigSpec.IntValue maxStacksAttackSpeed;
        public final ForgeConfigSpec.IntValue maxStacksBurstingRadius;
        public final ForgeConfigSpec.IntValue maxStacksFiringRate;

        // ===== 战甲击杀叠层 / Warframe Kill Stack =====
        public final ForgeConfigSpec.IntValue warframeStackDecayTicks;
        public final ForgeConfigSpec.IntValue maxStacksHealth;
        public final ForgeConfigSpec.IntValue maxStacksShield;
        public final ForgeConfigSpec.IntValue maxStacksArmor;
        public final ForgeConfigSpec.IntValue maxStacksSprintSpeed;
        public final ForgeConfigSpec.IntValue maxStacksShieldRecoveryRate;
        public final ForgeConfigSpec.IntValue maxStacksShieldRecoveryDelay;
        public final ForgeConfigSpec.IntValue maxStacksFireProtection;
        public final ForgeConfigSpec.IntValue maxStacksElectricProtection;
        public final ForgeConfigSpec.IntValue maxStacksHomologousProtection;
        public final ForgeConfigSpec.IntValue maxStacksResponseRate;
        public final ForgeConfigSpec.IntValue maxStacksItemDropMultiplier;
        public final ForgeConfigSpec.IntValue maxStacksDiggingSpeed;

        // ===== 实体生成 / Entity Spawning =====
        public final ForgeConfigSpec.IntValue kuvaLichSpawnWeight;
        public final ForgeConfigSpec.IntValue kuvaLichMinSpawnCount;
        public final ForgeConfigSpec.IntValue kuvaLichMaxSpawnCount;
        public final ForgeConfigSpec.IntValue kuvaSlaveSpawnWeight;
        public final ForgeConfigSpec.IntValue kuvaSlaveMinSpawnCount;
        public final ForgeConfigSpec.IntValue kuvaSlaveMaxSpawnCount;

        // ===== 生成密度限制 / Spawn Crowding =====
        public final ForgeConfigSpec.IntValue kuvaLichMaxNearby;
        public final ForgeConfigSpec.IntValue kuvaLichNearbyRadius;
        public final ForgeConfigSpec.IntValue kuvaLichMinSpacing;
        public final ForgeConfigSpec.IntValue kuvaSlaveMaxNearby;
        public final ForgeConfigSpec.IntValue kuvaSlaveNearbyRadius;
        public final ForgeConfigSpec.IntValue kuvaSlaveMinSpacing;

        // ===== 矿石掉落概率 / Ore Drop Chances =====
        public final ForgeConfigSpec.IntValue cardDropChanceWithEnchant;
        public final ForgeConfigSpec.IntValue baseCardDropChance;
        public final ForgeConfigSpec.DoubleValue fortuneReductionPerLevel;
        public final ForgeConfigSpec.IntValue minCardDropChance;
        public final ForgeConfigSpec.IntValue commonModuleDropChance;
        public final ForgeConfigSpec.IntValue uncommonModuleDropChance;
        public final ForgeConfigSpec.IntValue rareModuleDropChance;
        public final ForgeConfigSpec.IntValue expMultiplier;

        // ===== 赤毒奴仆掉落 / Kuva Slave Drops =====
        public final ForgeConfigSpec.IntValue slaveKuvaDropChance;
        public final ForgeConfigSpec.IntValue slaveKuvaMinAmount;
        public final ForgeConfigSpec.IntValue slaveKuvaMaxAmount;
        public final ForgeConfigSpec.IntValue slaveRivenSliverDropChance;
        public final ForgeConfigSpec.IntValue slaveRequiemGemBaseChance;
        public final ForgeConfigSpec.DoubleValue slaveRequiemGemLootingBonus;

        // ===== 赤毒玄骸掉落 / Kuva Master Drops =====
        public final ForgeConfigSpec.IntValue masterKuvaMinAmount;
        public final ForgeConfigSpec.IntValue masterKuvaMaxAmount;
        public final ForgeConfigSpec.IntValue masterRivenSliverMinAmount;
        public final ForgeConfigSpec.IntValue masterRivenSliverMaxAmount;
        public final ForgeConfigSpec.IntValue masterPrimeModuleChance;

        // ===== 通用掉落 / Common Drops =====
        public final ForgeConfigSpec.IntValue moduleWeaponRatio;

        // ===== 战利品效果倍率 / Item Drop Effect Multiplier =====
        public final ForgeConfigSpec.DoubleValue itemDropEffectMultiplier;

        // ===== 冒险指南 / Field Guide =====
        public final ForgeConfigSpec.BooleanValue enableGuidebook;

        // ===== 挖矿倍率 / Ore Drop Multiplier =====
        public final ForgeConfigSpec.BooleanValue enableOreDropMultiplier;
        public final ForgeConfigSpec.DoubleValue oreDropEffectMultiplier;
        public final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> oreDropWhitelist;
        public final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> oreDropBlacklist;

        // ===== 多槽位装备模组系统 / Multi-Slot Equipment Module System =====
        public final ForgeConfigSpec.BooleanValue enableOffhandModule;
        public final ForgeConfigSpec.BooleanValue enableHelmetModule;
        public final ForgeConfigSpec.BooleanValue enableChestplateModule;
        public final ForgeConfigSpec.BooleanValue enableLeggingsModule;
        public final ForgeConfigSpec.BooleanValue enableBootsModule;
        public final ForgeConfigSpec.BooleanValue enableCuriosModule;
        public final ForgeConfigSpec.IntValue curiosModuleMaxSlots;
        public final ForgeConfigSpec.DoubleValue offhandEffectMultiplier;
        public final ForgeConfigSpec.DoubleValue armorEffectMultiplier;
        public final ForgeConfigSpec.DoubleValue curiosEffectMultiplier;

        // ===== 三合一合成系统 / Recast Crafting System =====
        public final ForgeConfigSpec.BooleanValue enablePrimeModuleRecast;
        public final ForgeConfigSpec.BooleanValue enableRivenModuleRecast;
        public final ForgeConfigSpec.BooleanValue enableCrossTierRecast;
        public final ForgeConfigSpec.BooleanValue enableWarframeModuleRecast;
        public final ForgeConfigSpec.BooleanValue enableWarframePrimeModuleRecast;
        public final ForgeConfigSpec.BooleanValue enableWarframeRivenModuleRecast;
        public final ForgeConfigSpec.BooleanValue enableWarframeCrossTierRecast;

        // ===== TACZ枪械永久强化 / TACZ Gun Permanent Enhancement =====

        /** 是否启用TACZ枪械永久强化功能 */
        public final ForgeConfigSpec.BooleanValue taczGunEnhanceEnable;
        /** 每次强化增加的伤害百分比（基于初始值，线性叠加） */
        public final ForgeConfigSpec.DoubleValue taczGunEnhancePercent;
        /** 最大强化次数（-1 = 无限制） */
        public final ForgeConfigSpec.IntValue taczGunEnhanceMaxCount;

        // ===== 模组等级系统 / Module Level System =====
        public final ForgeConfigSpec.BooleanValue enableModuleLevelSystem;
        public final ForgeConfigSpec.IntValue moduleMaxLevel;
        public final ForgeConfigSpec.DoubleValue endoDropChance;
        public final ForgeConfigSpec.IntValue endoLastLevelCost;
        public final ForgeConfigSpec.DoubleValue endoCostExponent;
        public final ForgeConfigSpec.IntValue endoDropMinAmount;
        public final ForgeConfigSpec.IntValue endoDropMaxAmount;
        public final ForgeConfigSpec.BooleanValue enableMasteryOnReveal;

        // ===== 第三方魔法识别 / Third-party Magic Recognition =====

        /** 是否把第三方魔法模组的法术伤害识别为魔法伤害（总开关） */
        public final ForgeConfigSpec.BooleanValue enableThirdPartyMagicRecognition;
        /** 按命名空间整体算魔法的模组 id 列表 */
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> magicDamageNamespaces;
        /** 精确算魔法的伤害类型 id 列表 */
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> magicDamageTypeWhitelist;
        /** 精确不算魔法的伤害类型 id 列表（优先级最高） */
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> magicDamageTypeBlacklist;

        /** 命名空间默认值：目前确认过伤害源结构的五个魔法模组 */
        public static final List<String> DEFAULT_MAGIC_DAMAGE_NAMESPACES = Arrays.asList(
                "irons_spellbooks", "gtbcs_geomancy_plus", "goety", "ars_nouveau", "sweetmagic");

        /** 白名单默认值：空 */
        public static final List<String> DEFAULT_MAGIC_DAMAGE_TYPE_WHITELIST = Arrays.asList();

        /** 黑名单默认值：Goety 的召唤物攻击、镰刀/末影刃斩击、战利品爆炸、遣散 */
        public static final List<String> DEFAULT_MAGIC_DAMAGE_TYPE_BLACKLIST = Arrays.asList(
                "goety:summon", "goety:sword", "goety:loot_explode", "goety:loot_explode_owned", "goety:dismissed");

        // ===== 专属玄骸 / Personal Kuva Lich =====
        public final ForgeConfigSpec.DoubleValue lichRageOnlineMinutes;
        public final ForgeConfigSpec.DoubleValue lichRagePerThrallExecution;
        public final ForgeConfigSpec.DoubleValue lichRagePerProgressPoint;
        public final ForgeConfigSpec.DoubleValue lichRagePerClueRevealed;
        public final ForgeConfigSpec.DoubleValue lichBirthRage;
        public final ForgeConfigSpec.DoubleValue lichMigrationRage;
        public final ForgeConfigSpec.IntValue lichArrivalDelayMinSeconds;
        public final ForgeConfigSpec.IntValue lichArrivalDelayMaxSeconds;
        public final ForgeConfigSpec.DoubleValue lichCooldownMinutes;
        public final ForgeConfigSpec.IntValue lichCommLeadTicks;
        public final ForgeConfigSpec.IntValue lichSpawnMinDistance;
        public final ForgeConfigSpec.IntValue lichSpawnMaxDistance;
        public final ForgeConfigSpec.IntValue lichLeashDistance;
        public final ForgeConfigSpec.IntValue lichIdleDepartSeconds;
        public final ForgeConfigSpec.IntValue lichRepositionSeconds;
        public final ForgeConfigSpec.IntValue lichRepositionMax;
        public final ForgeConfigSpec.IntValue lichLoginGraceSeconds;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> lichHuntDimensions;
        public final ForgeConfigSpec.BooleanValue lichHuntCreative;
        public final ForgeConfigSpec.DoubleValue lichRandomTauntMinutes;
        public final ForgeConfigSpec.DoubleValue lichRandomTauntChance;
        public final ForgeConfigSpec.EnumValue<LichCommEcho> lichCommChatEcho;
        public final ForgeConfigSpec.BooleanValue lichVariedTraits;
        public final ForgeConfigSpec.DoubleValue lichRankHealthStep;
        public final ForgeConfigSpec.BooleanValue lichWildAllowed;
        public final ForgeConfigSpec.BooleanValue lichPurgeLegacy;
        public final ForgeConfigSpec.DoubleValue lichEphemeraChance;
        public final ForgeConfigSpec.BooleanValue lichEphemeraBackfill;
        public final ForgeConfigSpec.BooleanValue convertEnabled;
        public final ForgeConfigSpec.IntValue convertChoiceSeconds;
        public final ForgeConfigSpec.IntValue allyRosterSize;
        public final ForgeConfigSpec.BooleanValue allyEnabled;
        public final ForgeConfigSpec.DoubleValue allyAssistChance;
        public final ForgeConfigSpec.DoubleValue allyTriggerHealthRatio;
        public final ForgeConfigSpec.IntValue allyRetrySeconds;
        public final ForgeConfigSpec.IntValue allyCooldownMinutes;
        public final ForgeConfigSpec.IntValue allyMaxStaySeconds;
        public final ForgeConfigSpec.IntValue allyMaxActive;
        public final ForgeConfigSpec.DoubleValue allyHealthScale;
        public final ForgeConfigSpec.DoubleValue allyDamageScale;

        // ===== 赤毒幼体 / Kuva Larvling =====
        public final ForgeConfigSpec.BooleanValue larvlingEnabled;
        public final ForgeConfigSpec.DoubleValue larvlingIntervalMinMinutes;
        public final ForgeConfigSpec.DoubleValue larvlingIntervalMaxMinutes;
        public final ForgeConfigSpec.IntValue larvlingDownedSeconds;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> larvlingDimensions;

        // ===== 奴仆小队 / Thrall Squads =====
        public final ForgeConfigSpec.BooleanValue thrallSquadEnabled;
        public final ForgeConfigSpec.IntValue thrallSquadIntervalMinSeconds;
        public final ForgeConfigSpec.IntValue thrallSquadIntervalMaxSeconds;
        public final ForgeConfigSpec.IntValue thrallSquadSizeMin;
        public final ForgeConfigSpec.IntValue thrallSquadSizeMax;
        public final ForgeConfigSpec.IntValue thrallSquadMaxNearby;
        public final ForgeConfigSpec.IntValue thrallSquadRadius;
        public final ForgeConfigSpec.IntValue thrallSquadMaxPerHour;
        public final ForgeConfigSpec.IntValue thrallSquadSpawnSafeRadius;
        public final ForgeConfigSpec.IntValue thrallSquadResumeDelaySeconds;
        public final ForgeConfigSpec.IntValue thrallSquadRetrySeconds;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> thrallSquadDimensions;
        public final ForgeConfigSpec.IntValue thrallProgressShareRange;

        /** 玄骸的通讯台词要不要同时进聊天栏 */
        public enum LichCommEcho {
            /** 都不进 */
            NONE,
            /** 只有重要的几类进（诞生、判错、遗言、被它打死等） */
            IMPORTANT,
            /** 全部进 */
            ALL
        }

        /**
         * 构造赤毒玄骸系统配置
         *
         * @param builder Forge 配置规范构建器
         */
        public KuvaLichConfig(ForgeConfigSpec.Builder builder) {
            builder.comment("═══════════════════════════════════════════════════════════════")
                    .comment("Kuva Lich System Configuration")
                    .comment("赤毒玄骸系统配置")
                    .comment("═══════════════════════════════════════════════════════════════")
                    .push("kuva_lich");

            builder.comment("")
                    .comment("═══ Debug Logging / 调试日志 ═══");

            enableDetailedLogging = builder
                    .comment("Enable detailed debug logging")
                    .comment("启用详细调试日志")
                    .define("enableDetailedLogging", false);

            builder.comment("")
                    .comment("═══ Shield System / 护盾系统 ═══");

            shieldCapMultiplier = builder
                    .comment("Shield cap multiplier (based on max health)")
                    .comment("护盾上限倍率(基于最大生命值)")
                    .comment("Formula: Shield Cap = Max Health × Shield Attribute × This Multiplier")
                    .comment("公式: 护盾上限 = 最大生命值 × 护盾属性 × 此倍率")
                    .defineInRange("shieldCapMultiplier", 0.5, 0.0, 10.0);

            builder.comment("")
                    .comment("═══ Item Confiscation System / 物品没收系统 ═══");

            confiscationChance = builder
                    .comment("Item confiscation chance (%)")
                    .comment("物品没收概率(%)")
                    .defineInRange("confiscationChance", 1.0, 0.0, 100.0);

            maxConfiscatedItems = builder
                    .comment("Maximum number of items a Kuva Lich can confiscate per riddle cycle")
                    .comment("每个解密周期中赤毒玄骸最多没收的物品数量")
                    .comment("0 = disable confiscation regardless of chance")
                    .comment("0 = 无论概率如何都禁用没收")
                    .defineInRange("maxConfiscatedItems", 128, 0, 1024);

            inboxLoginDelayTicks = builder
                    .comment("Ticks after login before pending items (finale rewards, returned confiscations) are first placed into the inventory (20 ticks = 1 second)")
                    .comment("Raise this if the server runs a plugin that restores player inventories some time after login, so delivered items are not overwritten")
                    .comment("玩家登录后，待领取物品（终结奖励、归还的没收物品）首次放入背包前的等待时间（tick，20 tick 为 1 秒）")
                    .comment("服务器装有在登录后一段时间才恢复玩家背包的插件时，可调大此值，避免放入的物品被恢复的背包覆盖")
                    .defineInRange("inboxLoginDelayTicks", 200, 20, 6000);

            requiemUltimatumDropChance = builder
                    .comment("Requiem Ultimatum drop chance after successful decryption (%)")
                    .comment("成功破解后安魂通牒掉落几率(%)")
                    .defineInRange("requiemUltimatumDropChance", 25.0, 0.0, 100.0);

            builder.comment("")
                    .comment("═══ First Strike / 先攻附魔 ═══");

            firstStrikeMaxMultiplier = builder
                    .comment("Maximum damage multiplier of the First Strike enchantment (level 1 = x2, +0.5 per level)")
                    .comment("0 = no limit; levels above the enchanting table maximum keep raising the multiplier")
                    .comment("先攻附魔的伤害倍率上限（1 级 ×2，每级 +0.5）")
                    .comment("0 = 不限制；超过附魔台上限的等级会继续提高倍率")
                    .defineInRange("firstStrikeMaxMultiplier", 0.0, 0.0, 1000.0);

            builder.comment("")
                    .comment("═══ Decryption Progress / 解密进度 ═══");

            minDecryptionProgress = builder
                    .comment("Minimum decryption progress for executing a Kuva Thrall (or killing it when Thralls don't go down); a Lich gives this times masterPotionMultiplier")
                    .comment("每处决一只奴仆获得的最小解密进度（奴仆不用处决时就是击杀一只）；玄骸给的是这个乘以 masterPotionMultiplier")
                    .comment("Defaults are 25% higher than before; existing config files are not changed")
                    .comment("默认值比旧版多 25%；已经生成的配置文件不会自动改")
                    .defineInRange("minDecryptionProgress", 6, 0, Integer.MAX_VALUE);

            maxDecryptionProgress = builder
                    .comment("Maximum decryption progress for executing a Kuva Thrall (or killing it when Thralls don't go down); a Lich gives this times masterPotionMultiplier")
                    .comment("每处决一只奴仆获得的最大解密进度（奴仆不用处决时就是击杀一只）；玄骸给的是这个乘以 masterPotionMultiplier")
                    .comment("Defaults are 25% higher than before; existing config files are not changed")
                    .comment("默认值比旧版多 25%；已经生成的配置文件不会自动改")
                    .defineInRange("maxDecryptionProgress", 19, 0, Integer.MAX_VALUE);

            firstStage = builder
                    .comment("First stage decryption requirement")
                    .comment("第一阶段解密所需点数")
                    .defineInRange("firstStage", 60, 1, Integer.MAX_VALUE);

            secondStage = builder
                    .comment("Second stage decryption requirement")
                    .comment("第二阶段解密所需点数")
                    .defineInRange("secondStage", 84, 1, Integer.MAX_VALUE);

            thirdStage = builder
                    .comment("Third stage decryption requirement")
                    .comment("第三阶段解密所需点数")
                    .defineInRange("thirdStage", 120, 1, Integer.MAX_VALUE);

            masterPotionMultiplier = builder
                    .comment("Executing a Kuva Lich without all three cards in place, or failing the judgement, gives the Thrall progress range times this")
                    .comment("卡没放齐就处决玄骸、或者判错时，玄骸给的解密进度是奴仆的上下限各乘以这个倍率")
                    .defineInRange("masterPotionMultiplier", 3.0, 1.0, Double.MAX_VALUE);

            builder.comment("")
                    .comment("═══ Mercy / 怜悯之击 ═══");

            mercyEnabled = builder
                    .comment("Kuva Liches and Thralls go down instead of dying and must be finished with Mercy. When off, they die at once and the Requiem is judged on the spot")
                    .comment("玄骸和奴仆受到致命伤时倒地，要用怜悯之击终结；关掉后直接死亡、当场判定安魂")
                    .define("mercyEnabled", true);

            mercyThralls = builder
                    .comment("Thralls also go down; only an executed Thrall gives decryption progress and loot")
                    .comment("奴仆也会倒地；只有被处决的奴仆才给解密进度和掉落")
                    .define("mercyThralls", true);

            mercyDownedSeconds = builder
                    .comment("Seconds a downed Lich or Thrall waits. A downed Lich refills the emptied health segment over this time and gets back up if nobody uses Mercy; after 3 such downs in a row it escapes. A Thrall fades away, giving nothing")
                    .comment("倒地后等多少秒。专属玄骸倒地期间这一段血慢慢回满，到时没人处决就站起来接着打，连续 3 次都没人处决就逃走；奴仆到时消散，什么都不给")
                    .comment("Default lowered from 60 to 20; existing config files are not changed")
                    .comment("默认值从 60 改成 20；已经生成的配置文件不会自动改")
                    .defineInRange("mercyDownedSeconds", 20, 10, 600);

            mercyReach = builder
                    .comment("How close you must be to use Mercy (blocks)")
                    .comment("离多近才能按键处决（格）")
                    .defineInRange("mercyReach", 3.0, 1.5, 6.0);

            mercyResumeFloorSeconds = builder
                    .comment("If a Mercy is interrupted before the first stab lands, the target stays down at least this many more seconds")
                    .comment("处决在第一刀落下前被打断时，目标至少还会再倒地这么多秒")
                    .defineInRange("mercyResumeFloorSeconds", 5, 0, 60);

            oullDropChance = builder
                    .comment("Chance (percent) that a failed Lich Mercy gives the executor an Oull, the wildcard Requiem card. Only rolls when at least one stab was correct")
                    .comment("处决玄骸失败时给处决者一张 Oull（万能安魂卡）的几率（百分比）；这次至少猜对一格才掷")
                    .defineInRange("oullDropChance", 25, 0, 100);

            builder.comment("")
                    .comment("═══ Lich Shield / 玄骸护盾 ═══");

            lichShieldRatio = builder
                    .comment("Shield of your own Kuva Lich = its max health × this. The shield takes damage before health; 0 = no shield")
                    .comment("专属玄骸的护盾 = 最大生命 × 这个倍率，先扣护盾再扣血；0 = 没有护盾")
                    .defineInRange("lichShieldRatio", 1.0, 0.0, 10.0);

            lichShieldDelaySeconds = builder
                    .comment("Seconds the Lich must go without taking damage before its shield starts to recharge (same as a player's base shield)")
                    .comment("玄骸多少秒没挨打护盾才开始恢复（和玩家护盾的基础延迟一样）")
                    .defineInRange("lichShieldDelaySeconds", 10, 0, 600);

            lichShieldBrokenDelayMultiplier = builder
                    .comment("If the hit broke the shield, the recharge delay is multiplied by this (same as a player's shield)")
                    .comment("这一下把护盾打空时，恢复延迟再乘以这个倍率（和玩家护盾一样）")
                    .defineInRange("lichShieldBrokenDelayMultiplier", 3.0, 1.0, 10.0);

            lichShieldRegenPercent = builder
                    .comment("Percent of the shield cap recharged per second once recharging (same as a player's base shield)")
                    .comment("开始恢复后每秒回护盾上限的百分之几（和玩家护盾的基础速率一样）")
                    .defineInRange("lichShieldRegenPercent", 1.0, 0.0, 100.0);

            builder.comment("")
                    .comment("═══ Damage System / 伤害系统 ═══");

            damageDisplay = builder
                    .comment("Display all damage numbers")
                    .comment("显示所有伤害数字")
                    .define("damageDisplay", false);

            enableDamageNumbers = builder
                    .comment("Enable damage number display (floating damage text)")
                    .comment("启用伤害跳字显示(飘字效果)")
                    .comment("When disabled, no damage packets will be sent to client")
                    .comment("关闭时将不会向客户端发送伤害数据包")
                    .define("enableDamageNumbers", true);

            mergeDamageNumbers = builder
                    .comment("Merge damage numbers on the same target within a short window into one")
                    .comment("把短时间内同一只怪身上的多条伤害数字合并成一条(数值累加、颜色取最高、图标取并集)")
                    .comment("This mod's own element damage only merges with the same element, so element icons stay accurate")
                    .comment("本模组自己的元素伤害只与同元素合并，保证元素图标准确")
                    .comment("Read on the client side; false = every hit shows its own number (old behaviour)")
                    .comment("由客户端读取；false = 每一下各显示一个数字(旧行为)")
                    .define("mergeDamageNumbers", true);

            mergeDamageWindowMs = builder
                    .comment("Merge window in milliseconds, counted from the first number in the group")
                    .comment("合并窗口(毫秒)，从这组的第一条数字出现开始算")
                    .comment("0 = disable merging")
                    .comment("0 = 不合并")
                    .defineInRange("mergeDamageWindowMs", 200, 0, 2000);

            damageNumberScale = builder
                    .comment("Size multiplier for damage numbers, applied on top of the per-tier size")
                    .comment("伤害数字的大小倍率，在各档暴击原有大小的基础上再乘")
                    .comment("Read on the client side; 1.0 = default size")
                    .comment("由客户端读取；1.0 = 默认大小")
                    .defineInRange("damageNumberScale", 1.0D, 0.1D, 5.0D);

            enableTrueDamage = builder
                    .comment("Enable true damage system (bypass setHealth and damage reduction)")
                    .comment("启用真伤系统(绕过setHealth和伤害减免)")
                    .comment("When enabled, will find and cache the real health field of entities")
                    .comment("启用时将查找并缓存实体真正的血量字段")
                    .comment("This bypasses custom health systems like Apollyon")
                    .comment("这会绕过自定义血量系统如Apollyon")
                    .comment("When disabled, will use standard setHealth method")
                    .comment("禁用时将使用标准的setHealth方法")
                    .define("enableTrueDamage", true);

            battleBoost = builder
                    .comment("Battle damage boost per second")
                    .comment("战斗中每秒伤害提升")
                    .defineInRange("battleBoost", 0.075, 0.0, Double.MAX_VALUE);

            reducedDamage = builder
                    .comment("Your damage to Kuva enemies is reduced by this per failed decryption (Lich rank)")
                    .comment("每次解密失败（玄骸等级 +1）你对赤毒敌人造成的伤害削减")
                    .defineInRange("reducedDamage", 0.0, 0.0, Double.MAX_VALUE);

            increaseDamage = builder
                    .comment("Damage you take from Kuva enemies is increased by this per failed decryption (Lich rank)")
                    .comment("每次解密失败（玄骸等级 +1）赤毒敌人对你造成的伤害提升")
                    .defineInRange("increaseDamage", 0.25, 0.0, Double.MAX_VALUE);

            splashMaxTargets = builder
                    .comment("Maximum number of mobs one attacker's bursting radius splash can hit per tick, nearest to the struck target first")
                    .comment("Mobs still in their hurt cooldown that this splash could not damage anyway are skipped and not counted")
                    .comment("0 = no limit")
                    .comment("每名攻击者每刻（1/20 秒）的爆炸半径溅射最多波及的生物数量，按与被命中目标的距离由近及远选取")
                    .comment("处于受击无敌、本次溅射本就无法造成伤害的生物会被跳过，不计入数量")
                    .comment("0 = 不限制")
                    .defineInRange("splashMaxTargets", 16, 0, 1024);

            builder.comment("")
                    .comment("═══ Element Damage Multipliers / 元素伤害倍率 ═══")
                    .comment("Independent multipliers for each damage-dealing element's triggered effect.")
                    .comment("各造成伤害的元素触发效果的独立倍率，仅影响元素触发时产生的额外伤害。")
                    .comment("Does NOT affect the element's contribution to total weapon damage calculation.")
                    .comment("不影响元素对武器总伤害计算的贡献，仅影响触发后的DOT/瞬发伤害。");

            elementFireDamageMultiplier = builder
                    .comment("Fire element triggered DOT damage multiplier")
                    .comment("火焰元素触发的持续伤害倍率")
                    .defineInRange("elementFireDamageMultiplier", 1.0, 0.0, 100.0);

            elementPoisonDamageMultiplier = builder
                    .comment("Poison element triggered DOT damage multiplier")
                    .comment("毒素元素触发的持续伤害倍率")
                    .defineInRange("elementPoisonDamageMultiplier", 1.0, 0.0, 100.0);

            elementSlashDamageMultiplier = builder
                    .comment("Slash element triggered DOT damage multiplier")
                    .comment("切割元素触发的持续伤害倍率")
                    .defineInRange("elementSlashDamageMultiplier", 1.0, 0.0, 100.0);

            elementGasDamageMultiplier = builder
                    .comment("Gas element triggered AOE DOT damage multiplier")
                    .comment("毒气元素触发的范围持续伤害倍率")
                    .defineInRange("elementGasDamageMultiplier", 1.0, 0.0, 100.0);

            elementElectricityDamageMultiplier = builder
                    .comment("Electricity element triggered instant damage multiplier")
                    .comment("电击元素触发的瞬发伤害倍率")
                    .defineInRange("elementElectricityDamageMultiplier", 1.0, 0.0, 100.0);

            electricChainTargets = builder
                    .comment("Maximum number of extra enemies a player's electricity proc chains to, 0 = no chain")
                    .comment("Chain hits also count towards splashMaxTargets")
                    .comment("玩家的电击触发最多再连到几个敌人，0 = 不连锁；同时占用 splashMaxTargets 的名额")
                    .defineInRange("electricChainTargets", 6, 0, 16);

            electricChainRadius = builder
                    .comment("Chain range in blocks, measured from the struck target")
                    .comment("电击连锁的范围（格），从被命中的目标算起")
                    .defineInRange("electricChainRadius", 3.0, 0.0, 16.0);

            electricChainDamage = builder
                    .comment("Chain damage as a fraction of the electricity proc damage, never above what the struck target takes")
                    .comment("连锁伤害占电击触发伤害的比例，不会高于被命中目标受到的电击伤害")
                    .defineInRange("electricChainDamage", 0.5, 0.0, 1.0);

            elementExplosionDamageMultiplier = builder
                    .comment("Explosion element triggered AOE damage multiplier")
                    .comment("爆炸元素触发的范围伤害倍率")
                    .defineInRange("elementExplosionDamageMultiplier", 1.0, 0.0, 100.0);

            builder.comment("")
                    .comment("═══ Weapon Level System / 武器等级系统 ═══");

            benchmarkLevel = builder
                    .comment("Weapon level benchmark")
                    .comment("武器等级基准")
                    .defineInRange("benchmarkLevel", 45, 0, Integer.MAX_VALUE);

            baseMinimumLevel = builder
                    .comment("Base minimum weapon level")
                    .comment("基础最低武器等级")
                    .defineInRange("baseMinimumLevel", 10, 0, Integer.MAX_VALUE);

            baseMaximumLevel = builder
                    .comment("Base maximum weapon level")
                    .comment("基础最高武器等级")
                    .defineInRange("baseMaximumLevel", 25, 0, Integer.MAX_VALUE);

            minimumLevelCapIncrease = builder
                    .comment("Minimum level cap increase per upgrade")
                    .comment("每次升级的最小等级下限提升")
                    .defineInRange("minimumLevelCapIncrease", 6, 0, Integer.MAX_VALUE);

            maximumLevelCapIncrease = builder
                    .comment("Maximum level cap increase per upgrade")
                    .comment("每次升级的最大等级上限提升")
                    .defineInRange("maximumLevelCapIncrease", 12, 0, Integer.MAX_VALUE);

            minimumLevel = builder
                    .comment("Absolute minimum weapon level")
                    .comment("绝对最低武器等级")
                    .defineInRange("minimumLevel", 25, 0, Integer.MAX_VALUE);

            maximumLevel = builder
                    .comment("Absolute maximum weapon level")
                    .comment("绝对最高武器等级")
                    .defineInRange("maximumLevel", 60, 0, Integer.MAX_VALUE);

            upgradeMultiplier = builder
                    .comment("Weapon upgrade multiplier (Requiem Evolve)")
                    .comment("武器升级倍率(安魂之融)")
                    .defineInRange("upgradeMultiplier", 0.1, 0.0, Double.MAX_VALUE);

            upgradeLimit = builder
                    .comment("Weapon upgrade limit")
                    .comment("武器升级次数上限")
                    .defineInRange("upgradeLimit", 9999, 0, Integer.MAX_VALUE);

            builder.comment("")
                    .comment("═══ Module Attribute Multiplier / 模组属性倍率 ═══")
                    .comment("Two independent multipliers for different attribute categories.")
                    .comment("两套独立倍率，分别控制不同类型词条，互不干扰，默认均为1.0。");

            moduleAttributeMultiplier = builder
                    .comment("General attribute multiplier — applies to all non-key attributes")
                    .comment("通用词条倍率 —— 应用于所有非关键词条")
                    .defineInRange("moduleAttributeMultiplier", 1.0, 0.0, 100.0);

            keyAttributeMultiplier = builder
                    .comment("Key attribute multiplier — applies independently to mechanical attributes")
                    .comment("关键词条倍率 —— 独立应用于机制性词条")
                    .defineInRange("keyAttributeMultiplier", 1.0, 0.0, 100.0);

            builder.comment("")
                    .comment("═══ Forma Lock System / 塑形块锁定系统 ═══");

            formaLockEnabled = builder
                    .comment("Enable Forma lock chance (each Forma re-roll may permanently lock the weapon panel)")
                    .comment("启用塑形块锁定概率(每次Forma洗面板可能永久锁定武器面板)")
                    .define("formaLockEnabled", false);

            formaLockChance = builder
                    .comment("Chance (%) to permanently lock weapon panel after Forma re-roll")
                    .comment("使用塑形块洗面板后永久锁定面板的概率(%)")
                    .comment("Only effective when formaLockEnabled is true")
                    .comment("仅在启用Forma锁定时生效")
                    .defineInRange("formaLockChance", 10.0, 0.0, 100.0);

            builder.comment("")
                    .comment("═══ Weapon Kill Stack System / 武器击杀叠层系统 ═══");

            weaponStackDecayTicks = builder
                    .comment("Weapon stack decay time (ticks), 200 ticks = 10 seconds")
                    .comment("武器叠层持续时间(ticks)，200 ticks = 10秒")
                    .defineInRange("weaponStackDecayTicks", 200, 20, 6000);

            maxStacksBaseDamage = builder
                    .comment("Base damage x status effects max stacks")
                    .comment("基础伤害 x 目标身上的每种异常状态最大层数")
                    .defineInRange("maxStacksBaseDamage", 20, 1, 100);

            maxStacksMultishot = builder
                    .comment("Multishot max stacks")
                    .comment("多重射击最大层数")
                    .defineInRange("maxStacksMultishot", 5, 1, 100);

            maxStacksMeleeCritMult = builder
                    .comment("Melee crit multiplier max stacks")
                    .comment("近战暴击伤害最大层数")
                    .defineInRange("maxStacksMeleeCritMult", 4, 1, 100);

            maxStacksTriggerChance = builder
                    .comment("Trigger chance max stacks")
                    .comment("触发几率最大层数")
                    .defineInRange("maxStacksTriggerChance", 4, 1, 100);

            maxStacksAttackRange = builder
                    .comment("Attack range max stacks")
                    .comment("攻击范围最大层数")
                    .defineInRange("maxStacksAttackRange", 5, 1, 100);

            maxStacksAttackSpeed = builder
                    .comment("Attack speed max stacks")
                    .comment("攻击速度最大层数")
                    .defineInRange("maxStacksAttackSpeed", 5, 1, 100);

            maxStacksBurstingRadius = builder
                    .comment("Bursting radius max stacks")
                    .comment("爆炸半径最大层数")
                    .defineInRange("maxStacksBurstingRadius", 5, 1, 100);

            maxStacksFiringRate = builder
                    .comment("Firing rate max stacks")
                    .comment("射速最大层数")
                    .defineInRange("maxStacksFiringRate", 10, 1, 100);

            builder.comment("")
                    .comment("═══ Warframe Kill Stack System / 战甲击杀叠层系统 ═══");

            warframeStackDecayTicks = builder
                    .comment("Warframe stack decay time (ticks), 400 ticks = 20 seconds")
                    .comment("战甲叠层持续时间(ticks)，400 ticks = 20秒")
                    .defineInRange("warframeStackDecayTicks", 400, 20, 6000);

            maxStacksHealth = builder
                    .comment("Health max stacks")
                    .comment("生命值最大层数")
                    .defineInRange("maxStacksHealth", 20, 1, 100);

            maxStacksShield = builder
                    .comment("Shield max stacks")
                    .comment("护盾容量最大层数")
                    .defineInRange("maxStacksShield", 20, 1, 100);

            maxStacksArmor = builder
                    .comment("Armor max stacks")
                    .comment("护甲最大层数")
                    .defineInRange("maxStacksArmor", 20, 1, 100);

            maxStacksSprintSpeed = builder
                    .comment("Sprint speed max stacks")
                    .comment("冲刺速度最大层数")
                    .defineInRange("maxStacksSprintSpeed", 20, 1, 100);

            maxStacksShieldRecoveryRate = builder
                    .comment("Shield recovery rate max stacks")
                    .comment("护盾恢复速率最大层数")
                    .defineInRange("maxStacksShieldRecoveryRate", 20, 1, 100);

            maxStacksShieldRecoveryDelay = builder
                    .comment("Shield recovery delay max stacks")
                    .comment("护盾恢复延迟最大层数")
                    .defineInRange("maxStacksShieldRecoveryDelay", 20, 1, 100);

            maxStacksFireProtection = builder
                    .comment("Fire protection max stacks")
                    .comment("火焰抗性最大层数")
                    .defineInRange("maxStacksFireProtection", 20, 1, 100);

            maxStacksElectricProtection = builder
                    .comment("Electric protection max stacks")
                    .comment("电击抗性最大层数")
                    .defineInRange("maxStacksElectricProtection", 20, 1, 100);

            maxStacksHomologousProtection = builder
                    .comment("Homologous protection max stacks")
                    .comment("同源抗性最大层数")
                    .defineInRange("maxStacksHomologousProtection", 20, 1, 100);

            maxStacksResponseRate = builder
                    .comment("Response rate max stacks")
                    .comment("恢复生命值倍率最大层数")
                    .defineInRange("maxStacksResponseRate", 20, 1, 100);

            maxStacksItemDropMultiplier = builder
                    .comment("Item drop multiplier max stacks")
                    .comment("战利品掉落倍率最大层数")
                    .defineInRange("maxStacksItemDropMultiplier", 20, 1, 100);

            maxStacksDiggingSpeed = builder
                    .comment("Digging speed max stacks")
                    .comment("挖掘速度最大层数")
                    .defineInRange("maxStacksDiggingSpeed", 20, 1, 100);

            builder.comment("")
                    .comment("═══ Entity Spawning / 实体生成 ═══")
                    .comment("Note: These values are read during world generation setup")
                    .comment("注意：这些值在世界生成初始化时读取，修改后重启游戏生效")
                    .comment("Neither Kuva Liches nor Thralls spawn naturally any more; the entries here are no longer read and stay only so old config files still load")
                    .comment("玄骸和奴仆都不再自然生成，这里几项已经不读了，留着只是为了老配置文件读起来不报错");

            kuvaLichSpawnWeight = builder
                    .comment("Unused: Kuva Liches no longer spawn naturally, they only hunt the player who gave birth to them")
                    .comment("已停用：玄骸不再自然生成，只会找上处决幼体让它诞生的那个玩家，这一项不起作用")
                    .defineInRange("kuvaLichSpawnWeight", 0, 0, Integer.MAX_VALUE);

            kuvaLichMinSpawnCount = builder
                    .comment("Kuva Lich minimum spawn count")
                    .comment("赤毒玄骸最小生成数量")
                    .comment("Unused: Kuva Liches no longer spawn naturally")
                    .comment("已停用：玄骸不再自然生成，这一项不起作用")
                    .defineInRange("kuvaLichMinSpawnCount", 1, 1, Integer.MAX_VALUE);

            kuvaLichMaxSpawnCount = builder
                    .comment("Kuva Lich maximum spawn count")
                    .comment("赤毒玄骸最大生成数量")
                    .comment("Unused: Kuva Liches no longer spawn naturally")
                    .comment("已停用：玄骸不再自然生成，这一项不起作用")
                    .defineInRange("kuvaLichMaxSpawnCount", 1, 1, Integer.MAX_VALUE);

            kuvaSlaveSpawnWeight = builder
                    .comment("Unused: Thralls no longer spawn in the wild, they come in squads to players who have a Lich (see thrallSquad*)")
                    .comment("已停用：奴仆不再在野外自然生成，改成一小队一小队地找有玄骸的玩家（见 thrallSquad* 几项），这一项不起作用")
                    .defineInRange("kuvaSlaveSpawnWeight", 35, 0, Integer.MAX_VALUE);

            kuvaSlaveMinSpawnCount = builder
                    .comment("Kuva Slave minimum spawn count")
                    .comment("赤毒奴仆最小生成数量")
                    .comment("Unused: Thralls no longer spawn in the wild")
                    .comment("已停用：奴仆不再在野外自然生成，这一项不起作用")
                    .defineInRange("kuvaSlaveMinSpawnCount", 1, 1, Integer.MAX_VALUE);

            kuvaSlaveMaxSpawnCount = builder
                    .comment("Kuva Slave maximum spawn count")
                    .comment("赤毒奴仆最大生成数量")
                    .comment("Unused: Thralls no longer spawn in the wild")
                    .comment("已停用：奴仆不再在野外自然生成，这一项不起作用")
                    .defineInRange("kuvaSlaveMaxSpawnCount", 1, 1, Integer.MAX_VALUE);

            builder.comment("")
                    .comment("═══ Spawn Crowding / 生成密度限制 ═══")
                    .comment("Natural spawns are refused when enough of the same kind are already nearby. Checked on every spawn attempt, so edits apply without a restart.")
                    .comment("自然生成时，附近同类已经够多就不再刷。每次生成尝试时现查，改完不用重启。")
                    .comment("Spawn weight above only decides how often a kind is picked; these limits decide how many can exist around you.")
                    .comment("上面的权重只决定抽到的频率，这里的上限才决定你身边同时能有多少只。");

            kuvaLichMaxNearby = builder
                    .comment("Max Kuva Lich within the radius below of a spawn point (0 = no limit)")
                    .comment("生成点半径内最多已有几只赤毒玄骸才允许再刷(0=不限)")
                    .comment("Unused: Kuva Liches no longer spawn naturally")
                    .comment("已停用：玄骸不再自然生成，这一项不起作用")
                    .defineInRange("kuvaLichMaxNearby", 1, 0, 64);

            kuvaLichNearbyRadius = builder
                    .comment("Radius in blocks used for the Kuva Lich limit above")
                    .comment("玄骸数量上限统计的半径(格)")
                    .comment("Unused: Kuva Liches no longer spawn naturally")
                    .comment("已停用：玄骸不再自然生成，这一项不起作用")
                    .defineInRange("kuvaLichNearbyRadius", 96, 8, 512);

            kuvaLichMinSpacing = builder
                    .comment("Minimum distance in blocks to another Kuva Lich for a new one to spawn (0 = no limit)")
                    .comment("新刷出的玄骸与已有玄骸的最小间距(格，0=不限)")
                    .comment("Unused: Kuva Liches no longer spawn naturally")
                    .comment("已停用：玄骸不再自然生成，这一项不起作用")
                    .defineInRange("kuvaLichMinSpacing", 48, 0, 512);

            kuvaSlaveMaxNearby = builder
                    .comment("Max Kuva Slave within the radius below of a spawn point (0 = no limit)")
                    .comment("生成点半径内最多已有几只赤毒奴仆才允许再刷(0=不限)")
                    .comment("Unused by this mod: Thralls no longer spawn in the wild; it only applies if another datapack adds them back. Squads use thrallSquadMaxNearby")
                    .comment("本模组已经不用：奴仆不再自然生成，只有别的数据包把奴仆加回刷怪表时才管用；小队的上限见 thrallSquadMaxNearby")
                    .defineInRange("kuvaSlaveMaxNearby", 4, 0, 64);

            kuvaSlaveNearbyRadius = builder
                    .comment("Radius in blocks used for the Kuva Slave limit above")
                    .comment("奴仆数量上限统计的半径(格)")
                    .comment("Unused by this mod: Thralls no longer spawn in the wild")
                    .comment("本模组已经不用：奴仆不再自然生成")
                    .defineInRange("kuvaSlaveNearbyRadius", 48, 8, 512);

            kuvaSlaveMinSpacing = builder
                    .comment("Minimum distance in blocks to another Kuva Slave for a new one to spawn (0 = no limit)")
                    .comment("新刷出的奴仆与已有奴仆的最小间距(格，0=不限)")
                    .comment("Unused by this mod: Thralls no longer spawn in the wild")
                    .comment("本模组已经不用：奴仆不再自然生成")
                    .defineInRange("kuvaSlaveMinSpacing", 12, 0, 512);

            builder.comment("")
                    .comment("═══ Requiem Destroyed Enchantment Drop Chances / 灭骸附魔掉落概率 ═══")
                    .comment("These control drop chances when mining Requiem Ore with the Requiem Destroyed enchantment")
                    .comment("这些控制使用灭骸附魔挖掘安魂矿石时的掉落概率");

            cardDropChanceWithEnchant = builder
                    .comment("Requiem Card drop chance (%) when tool has Requiem Destroyed enchantment")
                    .comment("持有灭骸附魔时安魂卡片掉落概率(%)")
                    .defineInRange("cardDropChanceWithEnchant", 100, 0, 100);

            baseCardDropChance = builder
                    .comment("Base Requiem Card drop chance (%) without the enchantment (affected by Fortune)")
                    .comment("无附魔时的基础安魂卡片掉落概率(%)(受时运影响)")
                    .defineInRange("baseCardDropChance", 25, 0, 100);

            fortuneReductionPerLevel = builder
                    .comment("Reduction to base card drop chance per Fortune level (%)")
                    .comment("每级时运对基础卡片掉落概率的削减量(%)")
                    .defineInRange("fortuneReductionPerLevel", 2.5, 0.0, 100.0);

            minCardDropChance = builder
                    .comment("Minimum card drop chance (%) even with high Fortune levels")
                    .comment("即使时运等级很高时的最低卡片掉落概率(%)")
                    .defineInRange("minCardDropChance", 5, 0, 100);

            commonModuleDropChance = builder
                    .comment("Common (Bronze) module drop chance (%) from Requiem Ore")
                    .comment("安魂矿石掉落青铜模组的概率(%)")
                    .defineInRange("commonModuleDropChance", 20, 0, 100);

            uncommonModuleDropChance = builder
                    .comment("Uncommon (Sliver) module drop chance (%) from Requiem Ore")
                    .comment("安魂矿石掉落白银模组的概率(%)")
                    .defineInRange("uncommonModuleDropChance", 10, 0, 100);

            rareModuleDropChance = builder
                    .comment("Rare (Gold) module drop chance (%) from Requiem Ore")
                    .comment("安魂矿石掉落黄金模组的概率(%)")
                    .defineInRange("rareModuleDropChance", 5, 0, 100);

            expMultiplier = builder
                    .comment("Experience multiplier when mining Requiem Ore with Requiem Destroyed enchantment")
                    .comment("持有灭骸附魔挖掘安魂矿石时的经验倍数")
                    .defineInRange("expMultiplier", 10, 1, 100);

            builder.comment("")
                    .comment("═══ Kuva Slave Drop Loot / 赤毒奴仆掉落战利品 ═══");

            slaveKuvaDropChance = builder
                    .comment("Chance (%) to drop Kuva when killed by player")
                    .comment("被玩家击杀时掉落赤毒的概率(%)")
                    .defineInRange("slaveKuvaDropChance", 25, 0, 100);

            slaveKuvaMinAmount = builder
                    .comment("Minimum number of Kuva dropped")
                    .comment("掉落赤毒的最小数量")
                    .defineInRange("slaveKuvaMinAmount", 1, 1, 64);

            slaveKuvaMaxAmount = builder
                    .comment("Maximum number of Kuva dropped")
                    .comment("掉落赤毒的最大数量")
                    .defineInRange("slaveKuvaMaxAmount", 4, 1, 64);

            slaveRivenSliverDropChance = builder
                    .comment("Chance (%) to drop Riven Sliver when killed by player")
                    .comment("被玩家击杀时掉落裂罅碎块的概率(%)")
                    .defineInRange("slaveRivenSliverDropChance", 5, 0, 100);

            slaveRequiemGemBaseChance = builder
                    .comment("Base chance (%) to drop Requiem Gem when killed by player")
                    .comment("被玩家击杀时掉落安魂宝石的基础概率(%)")
                    .defineInRange("slaveRequiemGemBaseChance", 33, 0, 100);

            slaveRequiemGemLootingBonus = builder
                    .comment("Requiem Gem chance bonus per looting enchantment level (%)")
                    .comment("每级抢夺附魔对安魂宝石掉落概率的加成(%)")
                    .defineInRange("slaveRequiemGemLootingBonus", 2.5, 0.0, 100.0);

            builder.comment("")
                    .comment("═══ Kuva Master Drop Loot / 赤毒玄骸掉落战利品 ═══");

            masterKuvaMinAmount = builder
                    .comment("Minimum number of Kuva dropped on death")
                    .comment("死亡时掉落赤毒的最小数量")
                    .defineInRange("masterKuvaMinAmount", 16, 1, 256);

            masterKuvaMaxAmount = builder
                    .comment("Maximum number of Kuva dropped on death")
                    .comment("死亡时掉落赤毒的最大数量")
                    .defineInRange("masterKuvaMaxAmount", 64, 1, 256);

            masterRivenSliverMinAmount = builder
                    .comment("Minimum number of Riven Sliver dropped on death")
                    .comment("死亡时掉落裂罅碎块的最小数量")
                    .defineInRange("masterRivenSliverMinAmount", 1, 1, 64);

            masterRivenSliverMaxAmount = builder
                    .comment("Maximum number of Riven Sliver dropped on death")
                    .comment("死亡时掉落裂罅碎块的最大数量")
                    .defineInRange("masterRivenSliverMaxAmount", 3, 1, 64);

            masterPrimeModuleChance = builder
                    .comment("Chance (%) to drop a Prime module instead of Riven module on death")
                    .comment("死亡时掉落Prime模组而非裂罅模组的概率(%)")
                    .defineInRange("masterPrimeModuleChance", 50, 0, 100);

            builder.comment("")
                    .comment("═══ Common Drop Settings / 通用掉落设置 ═══");

            moduleWeaponRatio = builder
                    .comment("When dropping a module, chance (%) it is a weapon module")
                    .comment("掉落模组时，该模组为武器模组的概率(%)")
                    .defineInRange("moduleWeaponRatio", 75, 0, 100);

            itemDropEffectMultiplier = builder
                    .comment("Effective multiplier for the item drop bonus from warframe modules (%)")
                    .comment("战甲模组的战利品掉落加成实际生效倍率(%)")
                    .comment("100 = full effect (default), 50 = half effect, 0 = no bonus")
                    .comment("100 = 完全生效(默认), 50 = 效果减半, 0 = 无加成")
                    .comment("If the scaled drop multiplier goes below zero, items may not drop at all")
                    .comment("如果缩放后的掉落倍率低于0，物品可能完全不掉落")
                    .defineInRange("itemDropEffectMultiplier", 100.0, 0.0, 1000.0);

            builder.comment("")
                    .comment("═══ Field Guide / 冒险指南 ═══");

            enableGuidebook = builder
                    .comment("Give the Field Guide on first join (right-click to open); existing players get one once after this update; waits until the inventory has room")
                    .comment("首次进服时发放冒险指南(右键打开)；版本更新后老玩家也会补发一次；背包满时等腾出空位再发")
                    .define("enableGuidebook", true);

            builder.comment("")
                    .comment("═══ Ore Drop Multiplier / 挖矿倍率 ═══")
                    .comment("Warframe attribute 'oreDropMultiplier': an INDEPENDENT multiplicative bucket")
                    .comment("applied AFTER vanilla Fortune, and only to ore blocks broken by a player.")
                    .comment("战甲词条 oreDropMultiplier：独立乘区，作用在原版时运结算之后，")
                    .comment("且只对玩家亲手挖掉的矿石生效。")
                    .comment("Silk Touch, self-drops and drops that are themselves ore blocks are skipped")
                    .comment("(otherwise the ore could be placed back and re-mined for infinite duplication).")
                    .comment("精准采集、掉落物就是方块自己、掉落物本身也是矿石方块，这三种一律跳过，")
                    .comment("否则可以摆回去再挖，无限刷。");

            enableOreDropMultiplier = builder
                    .comment("Enable the ore drop multiplier entirely")
                    .comment("总开关")
                    .define("enableOreDropMultiplier", true);

            oreDropEffectMultiplier = builder
                    .comment("How much of the module value actually applies, in percent")
                    .comment("模组词条值的实际生效倍率(%)，与战利品掉落倍率同一套语义")
                    .comment("100.0 = 完全生效(默认)；50.0 = 效果减半；0.0 = 不生效")
                    .defineInRange("oreDropEffectMultiplier", 100.0, 0.0, 1000.0);

            oreDropWhitelist = builder
                    .comment("Extra block ids treated as ore, beyond the kuvalich:mining_multiplier_ores tag")
                    .comment("额外视为矿石的方块 id（在 kuvalich:mining_multiplier_ores 标签之外再加）")
                    .comment("不少模组的矿石用了原版时运公式却不在 forge:ores，")
                    .comment("标签里已预置了能查到的那些；漏网的写在这里。")
                    .defineList("oreDropWhitelist", Compat.listOf(), o -> o instanceof String);

            oreDropBlacklist = builder
                    .comment("Block ids never treated as ore (highest priority, overrides tag and whitelist)")
                    .comment("永不视为矿石的方块 id（优先级最高，压过标签和白名单）")
                    .defineList("oreDropBlacklist", Compat.listOf(), o -> o instanceof String);

            // ═══════════════════════════════════════════════════════════════
            // 新增：多槽位装备模组系统
            // NEW: Multi-Slot Equipment Module System
            // ═══════════════════════════════════════════════════════════════

            builder.comment("")
                    .comment("═══ Multi-Slot Equipment Module System / 多槽位装备模组系统 ═══")
                    .comment("Controls which equipment slots contribute module attributes during combat.")
                    .comment("控制哪些装备槽位在战斗时贡献模组属性。")
                    .comment("Main hand weapon always provides base panel; other slots contribute bonus attributes only.")
                    .comment("主手武器始终提供基础面板；其他槽位仅贡献额外模组属性加成。")
                    .comment("Items in other slots must be gilded (have base data) for their modules to take effect.")
                    .comment("其他槽位的物品必须经过开光（有基础数据）其模组才会生效。");

            enableOffhandModule = builder
                    .comment("Enable off-hand (shield hand) module attribute contribution")
                    .comment("启用副手（盾牌手）的模组属性加成")
                    .define("enableOffhandModule", true);

            enableHelmetModule = builder
                    .comment("Enable helmet slot module attribute contribution")
                    .comment("启用头盔槽位的模组属性加成")
                    .define("enableHelmetModule", false);

            enableChestplateModule = builder
                    .comment("Enable chestplate slot module attribute contribution")
                    .comment("启用胸甲槽位的模组属性加成")
                    .define("enableChestplateModule", false);

            enableLeggingsModule = builder
                    .comment("Enable leggings slot module attribute contribution")
                    .comment("启用护腿槽位的模组属性加成")
                    .define("enableLeggingsModule", false);

            enableBootsModule = builder
                    .comment("Enable boots slot module attribute contribution")
                    .comment("启用靴子槽位的模组属性加成")
                    .define("enableBootsModule", false);

            enableCuriosModule = builder
                    .comment("Enable Curios trinket slot module attribute contribution (requires Curios mod)")
                    .comment("启用Curios饰品栏的模组属性加成(需要安装Curios模组)")
                    .define("enableCuriosModule", false);

            curiosModuleMaxSlots = builder
                    .comment("Maximum number of Curios slots to check for module attributes")
                    .comment("最大检查的Curios饰品槽位数量")
                    .comment("999 = check all slots (default), 1 = only check first slot")
                    .comment("999 = 检查所有槽位(默认), 1 = 只检查第一个槽位")
                    .defineInRange("curiosModuleMaxSlots", 999, 1, 999);

            offhandEffectMultiplier = builder
                    .comment("Effectiveness multiplier for off-hand module attributes (%)")
                    .comment("副手模组属性的生效倍率(%)")
                    .comment("100 = full effect, 50 = half effect (default), 0 = no effect")
                    .comment("100 = 完全生效, 50 = 半效(默认), 0 = 无效果")
                    .defineInRange("offhandEffectMultiplier", 50.0, 0.0, 100.0);

            armorEffectMultiplier = builder
                    .comment("Effectiveness multiplier for armor slot module attributes (%)")
                    .comment("护甲槽位模组属性的生效倍率(%)")
                    .comment("Applies to helmet, chestplate, leggings and boots equally")
                    .comment("统一应用于头盔、胸甲、护腿和靴子")
                    .comment("100 = full effect, 25 = quarter effect (default), 0 = no effect")
                    .comment("100 = 完全生效, 25 = 四分之一效果(默认), 0 = 无效果")
                    .defineInRange("armorEffectMultiplier", 25.0, 0.0, 100.0);

            curiosEffectMultiplier = builder
                    .comment("Effectiveness multiplier for Curios slot module attributes (%)")
                    .comment("饰品栏模组属性的生效倍率(%)")
                    .comment("100 = full effect, 25 = quarter effect (default), 0 = no effect")
                    .comment("100 = 完全生效, 25 = 四分之一效果(默认), 0 = 无效果")
                    .defineInRange("curiosEffectMultiplier", 25.0, 0.0, 100.0);

            // ═══════════════════════════════════════════════════════════════
            // 新增：三合一合成系统
            // NEW: Recast (3-to-1) Crafting System
            // ═══════════════════════════════════════════════════════════════

            builder.comment("")
                    .comment("═══ Recast Crafting System / 三合一合成系统 ═══")
                    .comment("Controls what module tiers can be used in 3-to-1 crafting at the Requiem Recast.")
                    .comment("控制安魂之铸中三合一合成支持的模组品质。")
                    .comment("Common/Uncommon/Rare (Bronze/Silver/Gold) tiers are always supported.")
                    .comment("青铜/白银/黄金品质始终支持三合一。")
                    .comment("Prime and Riven tiers require explicit opt-in below.")
                    .comment("Prime和裂罅品质需要在下方明确启用。");

            enablePrimeModuleRecast = builder
                    .comment("Allow weapon Prime modules in 3-to-1 crafting (output: unveiled Prime)")
                    .comment("允许武器Prime模组参与三合一(产出: 未揭示的Prime模组)")
                    .define("enablePrimeModuleRecast", false);

            enableRivenModuleRecast = builder
                    .comment("Allow weapon Riven modules in 3-to-1 crafting (output: unveiled Riven)")
                    .comment("允许武器裂罅模组参与三合一(产出: 未揭示的裂罅模组)")
                    .define("enableRivenModuleRecast", false);

            enableCrossTierRecast = builder
                    .comment("Allow mixing different tiers of weapon modules in 3-to-1 crafting")
                    .comment("允许不同品质的武器模组混合三合一")
                    .comment("Only applies to Common/Uncommon/Rare tiers; output tier is based on input ratio")
                    .comment("仅适用于青铜/白银/黄金品质；产出品质按放入比例随机")
                    .comment("Example: 2 Gold + 1 Bronze → ~67% chance Gold, ~33% chance Bronze")
                    .comment("示例: 2金+1铜 → 约67%概率出金, 约33%概率出铜")
                    .define("enableCrossTierRecast", true);

            enableWarframeModuleRecast = builder
                    .comment("Enable warframe module 3-to-1 crafting at the Requiem Recast")
                    .comment("启用战甲模组在安魂之铸中的三合一合成")
                    .define("enableWarframeModuleRecast", true);

            enableWarframePrimeModuleRecast = builder
                    .comment("Allow warframe Prime modules in 3-to-1 crafting (output: unveiled Prime)")
                    .comment("允许战甲Prime模组参与三合一(产出: 未揭示的Prime模组)")
                    .define("enableWarframePrimeModuleRecast", false);

            enableWarframeRivenModuleRecast = builder
                    .comment("Allow warframe Riven modules in 3-to-1 crafting (output: unveiled Riven)")
                    .comment("允许战甲裂罅模组参与三合一(产出: 未揭示的裂罅模组)")
                    .define("enableWarframeRivenModuleRecast", false);

            enableWarframeCrossTierRecast = builder
                    .comment("Allow mixing different tiers of warframe modules in 3-to-1 crafting")
                    .comment("允许不同品质的战甲模组混合三合一")
                    .comment("Same rules as weapon cross-tier: only Common/Uncommon/Rare, output based on ratio")
                    .comment("规则同武器跨品质: 仅青铜/白银/黄金, 产出按比例随机")
                    .define("enableWarframeCrossTierRecast", true);

            // ═══════════════════════════════════════════════════════════════
            // 新增：TACZ枪械永久强化系统
            // NEW: TACZ Gun Permanent Enhancement System
            // ═══════════════════════════════════════════════════════════════

            builder.comment("")
                    .comment("═══ TACZ Gun Permanent Enhancement / TACZ枪械永久强化 ═══")
                    .comment("Use Lich Reliquary + TACZ Gun at Requiem Evolve to permanently boost gun damage.")
                    .comment("在安魂之融中使用玄骸之遗 + TACZ枪械，永久提升枪械基础伤害。")
                    .comment("Each enhancement adds a fixed % of the gun's ORIGINAL damage (linear, not compound).")
                    .comment("每次强化增加枪械原始伤害的固定百分比（线性叠加，非复利）。");

            taczGunEnhanceEnable = builder
                    .comment("Enable TACZ gun permanent enhancement (Lich Reliquary + Gun)")
                    .comment("是否启用TACZ枪械永久强化（玄骸之遗 + 枪械）")
                    .define("taczGunEnhanceEnable", true);

            taczGunEnhancePercent = builder
                    .comment("Damage increase percentage per enhancement (linear, not compound)")
                    .comment("每次强化增加的伤害百分比（线性叠加，非复利）")
                    .comment("Example: 0.25 = +25% of original damage per enhancement")
                    .comment("示例：0.25 = 每次强化+25%原始伤害")
                    .defineInRange("taczGunEnhancePercent", 0.1, 0.01, 10000.0);

            taczGunEnhanceMaxCount = builder
                    .comment("Maximum enhancement count, -1 for unlimited")
                    .comment("最大强化次数，-1为无限制")
                    .defineInRange("taczGunEnhanceMaxCount", -1, -1, 10000);

            // ═══════════════════════════════════════════════════════════════
            // 新增：模组等级系统（内融核心 / Endo System）
            // ═══════════════════════════════════════════════════════════════

            builder.comment("")
                    .comment("═══ Module Level System / 模组等级系统 ═══")
                    .comment("When enabled, modules start at level 1 and must be upgraded with Endo.")
                    .comment("启用后，模组初始为1级，需要使用内融核心升级。")
                    .comment("When disabled, all modules work at full power (100%), same as before.")
                    .comment("关闭时，所有模组以满功率（100%）运作，与以前一样。");

            enableModuleLevelSystem = builder
                    .comment("Enable the module level system")
                    .comment("启用模组等级系统")
                    .define("enableModuleLevelSystem", true);

            moduleMaxLevel = builder
                    .comment("Maximum module level (each level = 1/maxLevel of original value)")
                    .comment("模组最大等级（每一级提供 1/最大等级 的原属性数值）")
                    .defineInRange("moduleMaxLevel", 10, 2, 100);

            endoDropChance = builder
                    .comment("Chance (%) to drop 1 Endo when killing a Monster with a gilded weapon")
                    .comment("使用开光武器击杀Monster时掉落1个内融核心的概率(%)")
                    .defineInRange("endoDropChance", 10.0, 0.0, 100.0);

            endoLastLevelCost = builder
                    .comment("Endo cost for the LAST level upgrade (not total)")
                    .comment("最后一级升级所需的内融核心数量（不是总数）")
                    .defineInRange("endoLastLevelCost", 64, 1, 1024);

            endoCostExponent = builder
                    .comment("Cost curve exponent (higher = more back-loaded, 2.0 = quadratic)")
                    .comment("费用曲线指数（越高越后期集中，2.0 = 二次曲线）")
                    .defineInRange("endoCostExponent", 2.0, 1.0, 5.0);
            endoDropMinAmount = builder
                    .comment("Minimum number of Endo dropped per drop event")
                    .comment("每次掉落内融核心的最小数量")
                    .defineInRange("endoDropMinAmount", 1, 1, 64);

            endoDropMaxAmount = builder
                    .comment("Maximum number of Endo dropped per drop event")
                    .comment("每次掉落内融核心的最大数量")
                    .defineInRange("endoDropMaxAmount", 5, 1, 64);
            enableMasteryOnReveal = builder
                    .comment("Apply mastery level when revealing modules (false = always level 1)")
                    .comment("揭示模组时是否赋予精通等级（false = 每次都是1级）")
                    .define("enableMasteryOnReveal", true);

            // ═══════════════════════════════════════════════════════════════
            // 新增：第三方魔法识别
            // NEW: Third-party Magic Recognition
            // ═══════════════════════════════════════════════════════════════

            builder.comment("")
                    .comment("═══ Third-party Magic Recognition / 第三方魔法识别 ═══")
                    .comment("Decides which damage counts as 'magic' for the magicDamage attribute and Kuva adaptive resistance.")
                    .comment("决定哪些伤害算「魔法伤害」（用于 magicDamage 词条与赤毒实体的适应性抗性）。")
                    .comment("Magic is an independent layer on top of the base melee/remote branch: it never replaces melee/remote/projectile bonuses.")
                    .comment("魔法是叠在近战/远程基础分支之上的独立层，不会取代近战/远程/弹射物加成。")
                    .comment("Vanilla rule always applies: message_id contains 'magic', or damage type is in minecraft:witch_resistant_to.")
                    .comment("原版规则始终生效：message_id 含 magic，或伤害类型在 minecraft:witch_resistant_to 里。")
                    .comment("Summon/pet melee hits (direct entity is a living minion of someone else) are never counted as magic.")
                    .comment("召唤物/宠物替主人挥砍的命中一律不算魔法。");

            enableThirdPartyMagicRecognition = builder
                    .comment("Enable third-party magic recognition (forge:is_magic tag + namespace/whitelist/blacklist rules)")
                    .comment("启用第三方魔法识别（forge:is_magic tag + 命名空间/白名单/黑名单规则）")
                    .define("enableThirdPartyMagicRecognition", true);

            magicDamageNamespaces = builder
                    .comment("Damage-type namespaces treated as magic as a whole, e.g. 'goety' covers goety:direct_shock, goety:hellfire, ...")
                    .comment("整个命名空间都算魔法的模组 id，例如 goety 覆盖 goety:direct_shock、goety:hellfire 等全部类型")
                    .defineList("magicDamageNamespaces", DEFAULT_MAGIC_DAMAGE_NAMESPACES, o -> o instanceof String);

            magicDamageTypeWhitelist = builder
                    .comment("Exact damage-type ids always treated as magic, e.g. 'somemod:arcane_bolt'")
                    .comment("精确算魔法的伤害类型 id，例如 somemod:arcane_bolt")
                    .defineList("magicDamageTypeWhitelist", DEFAULT_MAGIC_DAMAGE_TYPE_WHITELIST, o -> o instanceof String);

            magicDamageTypeBlacklist = builder
                    .comment("Exact damage-type ids never treated as magic (highest priority, overrides every other rule)")
                    .comment("精确不算魔法的伤害类型 id（优先级最高，压过其他所有规则）")
                    .defineList("magicDamageTypeBlacklist", DEFAULT_MAGIC_DAMAGE_TYPE_BLACKLIST, o -> o instanceof String);

            builder.comment("")
                    .comment("═══ Personal Kuva Lich / 专属玄骸 ═══")
                    .comment("Every player has one Kuva Lich of their own, born when they use Mercy on a Kuva Larvling. Its rage rises over time and with what the player does; when it is full the Lich comes hunting.")
                    .comment("每位玩家有一只自己的玄骸，处决赤毒幼体时诞生；它的怒气随时间和玩家的行为上涨，满了就来找主人。");

            lichRageOnlineMinutes = builder
                    .comment("Minutes of play for rage to fill on its own; 0 = time does not raise rage")
                    .comment("只靠在线时间，怒气从空到满要几分钟；0 = 不随时间涨")
                    .defineInRange("lichRageOnlineMinutes", 20.0, 0.0, 600.0);

            lichRagePerThrallExecution = builder
                    .comment("Rage gained per Thrall executed")
                    .comment("每处决一只奴仆加多少怒气")
                    .defineInRange("lichRagePerThrallExecution", 0.08, 0.0, 1.0);

            lichRagePerProgressPoint = builder
                    .comment("Rage gained per point of Murmur progress")
                    .comment("每 1 点密语进度加多少怒气")
                    .defineInRange("lichRagePerProgressPoint", 0.002, 0.0, 1.0);

            lichRagePerClueRevealed = builder
                    .comment("Rage gained per new Murmur revealed")
                    .comment("每揭示一条新密语加多少怒气")
                    .defineInRange("lichRagePerClueRevealed", 0.25, 0.0, 1.0);

            lichBirthRage = builder
                    .comment("Rage when a Lich is born")
                    .comment("刚诞生时的怒气")
                    .defineInRange("lichBirthRage", 0.0, 0.0, 1.0);

            lichMigrationRage = builder
                    .comment("Rage given to a Lich created for an existing save")
                    .comment("老存档补生时的怒气")
                    .defineInRange("lichMigrationRage", 0.35, 0.0, 1.0);

            lichArrivalDelayMinSeconds = builder
                    .comment("Earliest arrival after rage fills (seconds)")
                    .comment("怒气满后最早几秒来")
                    .defineInRange("lichArrivalDelayMinSeconds", 30, 0, 3600);

            lichArrivalDelayMaxSeconds = builder
                    .comment("Latest arrival after rage fills (seconds)")
                    .comment("怒气满后最晚几秒来")
                    .defineInRange("lichArrivalDelayMaxSeconds", 90, 0, 3600);

            lichCooldownMinutes = builder
                    .comment("Minimum minutes between encounters")
                    .comment("每次遭遇结束后至少隔几分钟才会再来")
                    .defineInRange("lichCooldownMinutes", 8.0, 0.0, 600.0);

            lichCommLeadTicks = builder
                    .comment("Ticks between the taunt and the Lich appearing")
                    .comment("通讯先到，过多少 tick 再现身")
                    .defineInRange("lichCommLeadTicks", 40, 0, 200);

            lichSpawnMinDistance = builder
                    .comment("Minimum appearance distance (blocks)")
                    .comment("现身点离你最近几格")
                    .defineInRange("lichSpawnMinDistance", 24, 8, 96);

            lichSpawnMaxDistance = builder
                    .comment("Maximum appearance distance (blocks)")
                    .comment("现身点离你最远几格")
                    .defineInRange("lichSpawnMaxDistance", 40, 8, 96);

            lichLeashDistance = builder
                    .comment("The Lich leaves when you are farther than this (blocks)")
                    .comment("你跑出这么远，它就离开")
                    .defineInRange("lichLeashDistance", 128, 32, 512);

            lichIdleDepartSeconds = builder
                    .comment("Seconds without fighting before it leaves; 0 = never")
                    .comment("这么久没和你交手，它就离开；0 = 不会")
                    .defineInRange("lichIdleDepartSeconds", 300, 0, 3600);

            lichRepositionSeconds = builder
                    .comment("Seconds stuck before it relocates near you; 0 = never")
                    .comment("追不到你这么久，就借赤毒雾挪到你附近；0 = 不挪")
                    .defineInRange("lichRepositionSeconds", 30, 0, 600);

            lichRepositionMax = builder
                    .comment("Relocations per encounter")
                    .comment("每次遭遇最多挪几次")
                    .defineInRange("lichRepositionMax", 3, 0, 20);

            lichLoginGraceSeconds = builder
                    .comment("Seconds after login before it may arrive")
                    .comment("登录后这么久内不会来找你")
                    .defineInRange("lichLoginGraceSeconds", 60, 0, 600);

            lichHuntDimensions = builder
                    .comment("Dimensions where it hunts you")
                    .comment("它会去哪些维度找你")
                    .defineList("lichHuntDimensions", Compat.listOf("minecraft:overworld"), o -> o instanceof String);

            lichHuntCreative = builder
                    .comment("Also hunts players in Creative or Spectator")
                    .comment("创造 / 旁观模式下也来找你")
                    .define("lichHuntCreative", false);

            lichRandomTauntMinutes = builder
                    .comment("Minimum minutes between random taunts; 0 = none")
                    .comment("狩猎中随机嘲讽至少间隔几分钟；0 = 不随机嘲讽")
                    .defineInRange("lichRandomTauntMinutes", 8.0, 0.0, 600.0);

            lichRandomTauntChance = builder
                    .comment("Base chance of a random taunt (rolled every 2 minutes, scaled by rage)")
                    .comment("随机嘲讽的基础概率（每 2 分钟掷一次，按怒气档位放大）")
                    .defineInRange("lichRandomTauntChance", 0.25, 0.0, 1.0);

            lichCommChatEcho = builder
                    .comment("Echo transmissions to chat: NONE / IMPORTANT / ALL")
                    .comment("通讯台词要不要同时进聊天栏：NONE 不进 / IMPORTANT 只进重要的 / ALL 全进")
                    .defineEnum("lichCommChatEcho", LichCommEcho.IMPORTANT);

            lichVariedTraits = builder
                    .comment("Each personal Lich rolls its own stats, weaknesses, resistances and skill strengths from its seed,")
                    .comment("leaning by personality (jovial: hits hard but fragile; logical: tough and adapts fast).")
                    .comment("Off = every personal Lich uses the same stats (weak to arrows, resists other projectiles and magic)")
                    .comment("每只专属玄骸按种子抽自己的面板、弱点抗性和各项技能的强弱，并按性格偏向（活泼：攻高血薄；理性：血厚、适应快）")
                    .comment("关掉 = 所有专属玄骸用同一套面板（弱弓箭，抗其他弹射物和魔法）")
                    .define("lichVariedTraits", true);

            lichRankHealthStep = builder
                    .comment("Personal Lich health and armor change by this much per Lich rank (rank 2 = 100%, capped at rank 6); 0 = not affected by rank")
                    .comment("专属玄骸的生命和护甲每级变化多少（2 级 = 100%，6 级封顶）；0 = 不随等级变")
                    .defineInRange("lichRankHealthStep", 0.15, 0.0, 1.0);

            lichWildAllowed = builder
                    .comment("Spawn eggs and commands may still create wild Liches (no rewards); off = refuse them")
                    .comment("刷怪蛋、命令还能造出无主玄骸（不给任何奖励）；关掉则直接不生成")
                    .define("lichWildAllowed", true);

            lichPurgeLegacy = builder
                    .comment("Remove naturally spawned Liches saved in old worlds")
                    .comment("读档时清掉以前自然生成、存在世界里的玄骸")
                    .define("lichPurgeLegacy", true);

            lichEphemeraChance = builder
                    .comment("Chance that a newly born personal Lich carries an Ephemera. Decided once at birth from the Lich's seed;")
                    .comment("changing this value does not affect Liches that already exist")
                    .comment("新诞生的专属玄骸携带幻纹的概率。诞生时按种子确定，修改后不影响已有的玄骸")
                    .defineInRange("lichEphemeraChance", 0.2, 0.0, 1.0);

            lichEphemeraBackfill = builder
                    .comment("Personal Liches born before Ephemera existed roll once (same seed, same result) when their owner logs in;")
                    .comment("off = such Liches never carry an Ephemera")
                    .comment("幻纹加入之前诞生的专属玄骸，在主人登录时按种子补定一次，同一种子结果相同。关闭后这些玄骸一律不带幻纹")
                    .define("lichEphemeraBackfill", true);

            convertEnabled = builder
                    .comment("When a Lich is finished off by Mercy, the player chooses between Convert (it becomes an ally, no weapon or rewards) and Vanquish;")
                    .comment("off = always Vanquish. Changing it during an open choice does not affect that execution")
                    .comment("用怜悯之击终结玄骸时，可在「感化」与「消灭」之间选择。感化的玄骸加入盟友名册，不获得其武器与奖励。关闭后一律消灭，修改不影响正在进行的选择")
                    .define("convertEnabled", true);

            convertChoiceSeconds = builder
                    .comment("Seconds the player has to choose; when time runs out the Lich is vanquished")
                    .comment("在感化与消灭之间作出选择的时限（秒），时限届满仍未选择的按消灭处理")
                    .defineInRange("convertChoiceSeconds", 10, 3, 30);

            allyRosterSize = builder
                    .comment("How many converted Liches the ally roster keeps; when full, converting another releases the earliest one")
                    .comment("盟友名册最多容纳的感化玄骸数量。名册已满时再次感化，最早感化的一只离开名册")
                    .defineInRange("allyRosterSize", 3, 1, 8);

            allyEnabled = builder
                    .comment("Converted Liches may appear as allies when their owner is in danger")
                    .comment("感化过的玄骸在主人危急时作为盟友前来助战")
                    .define("allyEnabled", true);

            allyAssistChance = builder
                    .comment("Chance that an ally appears each time the owner's health drops below the trigger ratio")
                    .comment("主人血量跌破触发比例时，盟友前来助战的概率")
                    .defineInRange("allyAssistChance", 0.25D, 0.0D, 1.0D);

            allyTriggerHealthRatio = builder
                    .comment("Health ratio below which a hit from a living non-player attacker rolls for an ally. One roll per drop;")
                    .comment("rolls again after health recovers above the ratio or after 30 seconds")
                    .comment("主人被非玩家的生物攻击后血量低于此比例时，判定一次盟友助战。每跌破一次只判定一次，血量回升到此比例以上或经过 30 秒后才再次判定")
                    .defineInRange("allyTriggerHealthRatio", 0.3D, 0.05D, 0.95D);

            allyRetrySeconds = builder
                    .comment("Seconds before another roll after a roll that did not bring an ally")
                    .comment("盟友助战判定未成功后，再次判定前的间隔秒数")
                    .defineInRange("allyRetrySeconds", 30, 1, 600);

            allyCooldownMinutes = builder
                    .comment("Minutes after an ally appears before one can appear again for the same player; saved with the player")
                    .comment("盟友前来助战后，同一名玩家在多少分钟内不再触发。冷却随玩家数据保存，重新登录不会清除")
                    .defineInRange("allyCooldownMinutes", 10, 0, 1440);

            allyMaxStaySeconds = builder
                    .comment("Longest time in seconds an ally stays before withdrawing")
                    .comment("盟友最多停留多少秒后退去")
                    .defineInRange("allyMaxStaySeconds", 120, 10, 3600);

            allyMaxActive = builder
                    .comment("Maximum number of allies present across the whole server; 0 = no limit")
                    .comment("全服同时在场的盟友数量上限，0 = 不限")
                    .defineInRange("allyMaxActive", 6, 0, 1000);

            allyHealthScale = builder
                    .comment("Multiplier on an ally's maximum health. Base stats are those it had when converted")
                    .comment("盟友最大生命的倍率，基础值取其被感化时的面板")
                    .defineInRange("allyHealthScale", 1.0D, 0.05D, 100.0D);

            allyDamageScale = builder
                    .comment("Multiplier on an ally's attack damage")
                    .comment("盟友攻击伤害的倍率")
                    .defineInRange("allyDamageScale", 1.0D, 0.0D, 100.0D);

            builder.comment("")
                    .comment("═══ Kuva Larvling / 赤毒幼体 ═══")
                    .comment("Players without a Lich are visited by a Kuva Larvling now and then. Down it, then use Mercy on it to give birth to your Lich (it carries the weapon your Lich will hold); hit it while it is down, or let the time run out, and it simply dies.")
                    .comment("还没有玄骸的玩家附近隔一阵会出现一只赤毒幼体。打倒后用怜悯之击处决它，你的玄骸就诞生了（它手里拿的就是玄骸将来的武器）；倒地时再打它、或者等时间过去，它就这么死了。");

            larvlingEnabled = builder
                    .comment("Larvlings appear near players who have no Lich yet. Off = no new Lich can be born except by admin command")
                    .comment("还没有玄骸的玩家附近会出现幼体；关掉后除了管理命令，不会再有新玄骸诞生")
                    .define("larvlingEnabled", true);

            larvlingIntervalMinMinutes = builder
                    .comment("Shortest play time (minutes) between one Larvling and the next; the timer runs only while you are online and have no Lich")
                    .comment("两只幼体之间至少要在线多少分钟；只在你在线、还没有玄骸时计时")
                    .defineInRange("larvlingIntervalMinMinutes", 10.0, 0.5, 600.0);

            larvlingIntervalMaxMinutes = builder
                    .comment("Longest play time (minutes) between one Larvling and the next; each wait is rolled between the two")
                    .comment("两只幼体之间最多在线多少分钟；每次在两者之间随机")
                    .defineInRange("larvlingIntervalMaxMinutes", 20.0, 0.5, 600.0);

            larvlingDownedSeconds = builder
                    .comment("Seconds a downed Larvling waits for Mercy before it dies")
                    .comment("幼体倒地后等多少秒，没人处决就死掉")
                    .defineInRange("larvlingDownedSeconds", 30, 10, 600);

            larvlingDimensions = builder
                    .comment("Dimensions where Larvlings appear")
                    .comment("幼体在哪些维度出现")
                    .defineList("larvlingDimensions", Compat.listOf("minecraft:overworld"), o -> o instanceof String);

            builder.comment("")
                    .comment("═══ Thrall Squads / 奴仆小队 ═══")
                    .comment("Thralls no longer spawn in the wild. Every so often a small squad shows up near each player who has a Lich.")
                    .comment("奴仆不再在野外自然生成，改成隔一段时间在每个有玄骸的玩家身边放一小队。");

            thrallSquadEnabled = builder
                    .comment("Send Thrall squads to players who have a Lich")
                    .comment("给有玄骸的玩家放奴仆小队")
                    .define("thrallSquadEnabled", true);

            thrallSquadIntervalMinSeconds = builder
                    .comment("Shortest time (seconds) between two squads for the same player")
                    .comment("同一个玩家两队之间至少隔多少秒")
                    .defineInRange("thrallSquadIntervalMinSeconds", 180, 5, 3600);

            thrallSquadIntervalMaxSeconds = builder
                    .comment("Longest time (seconds) between two squads; each wait is rolled between the two")
                    .comment("两队之间最多隔多少秒；每次在两者之间随机")
                    .defineInRange("thrallSquadIntervalMaxSeconds", 300, 5, 3600);

            thrallSquadSizeMin = builder
                    .comment("Fewest Thralls in a squad")
                    .comment("一队最少几只")
                    .defineInRange("thrallSquadSizeMin", 1, 1, 8);

            thrallSquadSizeMax = builder
                    .comment("Most Thralls in a squad")
                    .comment("一队最多几只")
                    .defineInRange("thrallSquadSizeMax", 2, 1, 8);

            thrallSquadMaxNearby = builder
                    .comment("No new squad while this many Thralls are already within the radius below; a squad that would go over is trimmed")
                    .comment("身边下面这个半径内已经有这么多只奴仆时不再放；放一队会超的话少放几只")
                    .defineInRange("thrallSquadMaxNearby", 4, 1, 32);

            thrallSquadRadius = builder
                    .comment("Radius (blocks) used for the count above")
                    .comment("上面那个数按多大半径数（格）")
                    .defineInRange("thrallSquadRadius", 48, 16, 128);

            thrallSquadMaxPerHour = builder
                    .comment("Most Thralls sent to one player in any 60 minutes (players standing together share each squad); 0 = no limit")
                    .comment("每个玩家任意 60 分钟内最多来几只奴仆（站在一起的人每队都算上）；0 = 不限")
                    .defineInRange("thrallSquadMaxPerHour", 20, 0, 1000);

            thrallSquadSpawnSafeRadius = builder
                    .comment("No squads within this many blocks (horizontal) of the world spawn, and none land there; 0 = off")
                    .comment("世界出生点这么多格内（水平距离）不放奴仆小队，落点也不在这个范围里；0 = 关")
                    .defineInRange("thrallSquadSpawnSafeRadius", 200, 0, 100000);

            thrallSquadResumeDelaySeconds = builder
                    .comment("When a player gets back to where squads can come (dimension, difficulty, game mode, spawn area...), the countdown is topped up to at least this many seconds; 0 = carry on with what was left")
                    .comment("从放不了的地方（维度、难度、游戏模式、出生点附近等）回到能放的地方时，剩余等待至少补到这么多秒；0 = 不补，接着剩下的数")
                    .defineInRange("thrallSquadResumeDelaySeconds", 30, 0, 3600);

            thrallSquadRetrySeconds = builder
                    .comment("Seconds to wait before trying again when no spot for a squad can be found")
                    .comment("找不到落点时隔多少秒再试")
                    .defineInRange("thrallSquadRetrySeconds", 15, 1, 600);

            thrallSquadDimensions = builder
                    .comment("Dimensions where Thrall squads are sent")
                    .comment("在哪些维度放奴仆小队")
                    .defineList("thrallSquadDimensions", Compat.listOf("minecraft:overworld"), o -> o instanceof String);

            thrallProgressShareRange = builder
                    .comment("When a player kills (or executes) a Thrall, every player with a Lich within this many blocks gains the same decryption progress; 0 = only the killer")
                    .comment("奴仆死于玩家之手时，这么多格内所有有玄骸的玩家都加同样多的解密进度；0 = 只给击杀者")
                    .defineInRange("thrallProgressShareRange", 48, 0, 256);

            builder.pop();
        }
    }

    /**
     * 矿石生成配置
     * <p>
     * 控制安魂矿石和经验矿石的生成参数。
     * 修改后需要重启游戏，仅对新生成区块有效。
     * </p>
     */
    public static class OreGenConfig {

        public final ForgeConfigSpec.IntValue requiemOreVeinCount;
        public final ForgeConfigSpec.IntValue requiemOreVeinSize;
        public final ForgeConfigSpec.IntValue requiemOreMinHeight;
        public final ForgeConfigSpec.IntValue requiemOreMaxHeight;
        public final ForgeConfigSpec.IntValue experienceOreVeinCount;
        public final ForgeConfigSpec.IntValue experienceOreVeinSize;
        public final ForgeConfigSpec.IntValue experienceOreMinHeight;
        public final ForgeConfigSpec.IntValue experienceOreMaxHeight;

        /**
         * 构造矿石生成配置
         *
         * @param builder Forge 配置规范构建器
         */
        public OreGenConfig(ForgeConfigSpec.Builder builder) {
            builder.comment("")
                    .comment("═══════════════════════════════════════════════════════════════")
                    .comment("Ore Generation Configuration")
                    .comment("矿石生成配置")
                    .comment("═══════════════════════════════════════════════════════════════")
                    .comment("⚠ Changes only take effect after restarting the game!")
                    .comment("⚠ 修改后需重启游戏才能生效！仅对新生成区块有效。")
                    .push("ore_gen");

            builder.comment("").comment("═══ Requiem Ore / 安魂矿石 ═══");

            requiemOreVeinCount = builder
                    .comment("Number of Requiem Ore veins per chunk (0 = disable)")
                    .comment("每个区块生成安魂矿石脉体数量(0=禁用)")
                    .defineInRange("requiemOreVeinCount", 8, 0, 256);

            requiemOreVeinSize = builder
                    .comment("Maximum blocks per Requiem Ore vein")
                    .comment("每个安魂矿石脉体最多包含的方块数")
                    .defineInRange("requiemOreVeinSize", 4, 1, 64);

            requiemOreMinHeight = builder
                    .comment("Minimum Y level for Requiem Ore generation")
                    .comment("安魂矿石生成的最低Y坐标")
                    .defineInRange("requiemOreMinHeight", -64, -64, 320);

            requiemOreMaxHeight = builder
                    .comment("Maximum Y level for Requiem Ore generation")
                    .comment("安魂矿石生成的最高Y坐标")
                    .defineInRange("requiemOreMaxHeight", 28, -64, 320);

            builder.comment("").comment("═══ Experience Ore / 经验矿石 ═══");

            experienceOreVeinCount = builder
                    .comment("Number of Experience Ore veins per chunk (0 = disable)")
                    .comment("每个区块生成经验矿石脉体数量(0=禁用)")
                    .defineInRange("experienceOreVeinCount", 16, 0, 256);

            experienceOreVeinSize = builder
                    .comment("Maximum blocks per Experience Ore vein")
                    .comment("每个经验矿石脉体最多包含的方块数")
                    .defineInRange("experienceOreVeinSize", 4, 1, 64);

            experienceOreMinHeight = builder
                    .comment("Minimum Y level for Experience Ore generation")
                    .comment("经验矿石生成的最低Y坐标")
                    .defineInRange("experienceOreMinHeight", -64, -64, 320);

            experienceOreMaxHeight = builder
                    .comment("Maximum Y level for Experience Ore generation")
                    .comment("经验矿石生成的最高Y坐标")
                    .defineInRange("experienceOreMaxHeight", 128, -64, 320);

            builder.pop();
        }
    }

    /**
     * 赤毒武器基础属性配置
     * <p>
     * 控制每种赤毒武器的攻击伤害、攻击速度和移动速度修正。
     * </p>
     */
    public static class KuvaWeaponConfig {

        /** 武器属性全局倍率 / Global weapon attribute multiplier */
        public final ForgeConfigSpec.DoubleValue attributeMultiplier;

        public final ForgeConfigSpec.DoubleValue attackDamageKuvaShildeg;
        public final ForgeConfigSpec.DoubleValue attackSpeedKuvaShildeg;
        public final ForgeConfigSpec.DoubleValue movementSpeedKuvaShildeg;

        public final ForgeConfigSpec.DoubleValue attackDamagePennant;
        public final ForgeConfigSpec.DoubleValue attackSpeedPennant;
        public final ForgeConfigSpec.DoubleValue movementSpeedPennant;

        public final ForgeConfigSpec.DoubleValue attackDamageGuandaoPrime;
        public final ForgeConfigSpec.DoubleValue attackSpeedGuandaoPrime;
        public final ForgeConfigSpec.DoubleValue movementSpeedGuandaoPrime;

        public final ForgeConfigSpec.DoubleValue attackDamageParacesis;
        public final ForgeConfigSpec.DoubleValue attackSpeedParacesis;
        public final ForgeConfigSpec.DoubleValue movementSpeedParacesis;

        public final ForgeConfigSpec.DoubleValue attackDamageArcaTitron;
        public final ForgeConfigSpec.DoubleValue attackSpeedArcaTitron;
        public final ForgeConfigSpec.DoubleValue movementSpeedArcaTitron;

        public final ForgeConfigSpec.DoubleValue attackDamageReaperPrime;
        public final ForgeConfigSpec.DoubleValue attackSpeedReaperPrime;
        public final ForgeConfigSpec.DoubleValue movementSpeedReaperPrime;

        public final ForgeConfigSpec.DoubleValue attackDamageVitrica;
        public final ForgeConfigSpec.DoubleValue attackSpeedVitrica;
        public final ForgeConfigSpec.DoubleValue movementSpeedVitrica;

        public final ForgeConfigSpec.DoubleValue attackDamageGramPrime;
        public final ForgeConfigSpec.DoubleValue attackSpeedGramPrime;
        public final ForgeConfigSpec.DoubleValue movementSpeedGramPrime;

        public final ForgeConfigSpec.DoubleValue attackDamageSanctiMagistar;
        public final ForgeConfigSpec.DoubleValue attackSpeedSanctiMagistar;
        public final ForgeConfigSpec.DoubleValue movementSpeedSanctiMagistar;

        public final ForgeConfigSpec.DoubleValue attackDamageDestrezaPrime;
        public final ForgeConfigSpec.DoubleValue attackSpeedDestrezaPrime;
        public final ForgeConfigSpec.DoubleValue movementSpeedDestrezaPrime;

        public final ForgeConfigSpec.DoubleValue attackDamagePrismaVeritux;
        public final ForgeConfigSpec.DoubleValue attackSpeedPrismaVeritux;
        public final ForgeConfigSpec.DoubleValue movementSpeedPrismaVeritux;

        public final ForgeConfigSpec.DoubleValue attackDamageMachete;
        public final ForgeConfigSpec.DoubleValue attackSpeedMachete;
        public final ForgeConfigSpec.DoubleValue movementSpeedMachete;

        public final ForgeConfigSpec.DoubleValue attackDamageKuvaGhoulsaw;
        public final ForgeConfigSpec.DoubleValue attackSpeedKuvaGhoulsaw;
        public final ForgeConfigSpec.DoubleValue movementSpeedKuvaGhoulsaw;

        public final ForgeConfigSpec.DoubleValue attackDamageCaustacyst;
        public final ForgeConfigSpec.DoubleValue attackSpeedCaustacyst;
        public final ForgeConfigSpec.DoubleValue movementSpeedCaustacyst;

        /**
         * 构造赤毒武器属性配置
         *
         * @param builder Forge 配置规范构建器
         */
        public KuvaWeaponConfig(ForgeConfigSpec.Builder builder) {
            builder.comment("")
                    .comment("═══════════════════════════════════════════════════════════════")
                    .comment("Kuva Weapon Base Attributes Configuration")
                    .comment("赤毒武器基础属性配置")
                    .comment("═══════════════════════════════════════════════════════════════")
                    .push("kuva_weapon");

            attributeMultiplier = builder
                    .comment("Weapon attribute multiplier")
                    .comment("武器属性倍率")
                    .defineInRange("attributeMultiplier", 1.5, 0.0, Double.MAX_VALUE);

            builder.comment("").comment("Kuva Shildeg / 赤毒希尔德");
            attackDamageKuvaShildeg = builder.defineInRange("attackDamageKuvaShildeg", 88.0, 0.0, Double.MAX_VALUE);
            attackSpeedKuvaShildeg = builder.defineInRange("attackSpeedKuvaShildeg", 0.7, 0.0, Double.MAX_VALUE);
            movementSpeedKuvaShildeg = builder.defineInRange("movementSpeedKuvaShildeg", -0.2, -1.0, 1.0);

            builder.comment("").comment("Pennant / 尖幡");
            attackDamagePennant = builder.defineInRange("attackDamagePennant", 56.0, 0.0, Double.MAX_VALUE);
            attackSpeedPennant = builder.defineInRange("attackSpeedPennant", 1.1, 0.0, Double.MAX_VALUE);
            movementSpeedPennant = builder.defineInRange("movementSpeedPennant", 0.025, -1.0, 1.0);

            builder.comment("").comment("Guandao Prime / 关刀Prime");
            attackDamageGuandaoPrime = builder.defineInRange("attackDamageGuandaoPrime", 32.0, 0.0, Double.MAX_VALUE);
            attackSpeedGuandaoPrime = builder.defineInRange("attackSpeedGuandaoPrime", 2.0, 0.0, Double.MAX_VALUE);
            movementSpeedGuandaoPrime = builder.defineInRange("movementSpeedGuandaoPrime", 0.075, -1.0, 1.0);

            builder.comment("").comment("Paracesis / 心智之殁");
            attackDamageParacesis = builder.defineInRange("attackDamageParacesis", 68.0, 0.0, Double.MAX_VALUE);
            attackSpeedParacesis = builder.defineInRange("attackSpeedParacesis", 0.9, 0.0, Double.MAX_VALUE);
            movementSpeedParacesis = builder.defineInRange("movementSpeedParacesis", -0.1, -1.0, 1.0);

            builder.comment("").comment("Arca Titron / 弧电振子锤");
            attackDamageArcaTitron = builder.defineInRange("attackDamageArcaTitron", 76.0, 0.0, Double.MAX_VALUE);
            attackSpeedArcaTitron = builder.defineInRange("attackSpeedArcaTitron", 0.75, 0.0, Double.MAX_VALUE);
            movementSpeedArcaTitron = builder.defineInRange("movementSpeedArcaTitron", -0.15, -1.0, 1.0);

            builder.comment("").comment("Reaper Prime / 收割者Prime");
            attackDamageReaperPrime = builder.defineInRange("attackDamageReaperPrime", 36.0, 0.0, Double.MAX_VALUE);
            attackSpeedReaperPrime = builder.defineInRange("attackSpeedReaperPrime", 1.75, 0.0, Double.MAX_VALUE);
            movementSpeedReaperPrime = builder.defineInRange("movementSpeedReaperPrime", 0.05, -1.0, 1.0);

            builder.comment("").comment("Vitrica / 金璃剑");
            attackDamageVitrica = builder.defineInRange("attackDamageVitrica", 100.0, 0.0, Double.MAX_VALUE);
            attackSpeedVitrica = builder.defineInRange("attackSpeedVitrica", 0.65, 0.0, Double.MAX_VALUE);
            movementSpeedVitrica = builder.defineInRange("movementSpeedVitrica", -0.2, -1.0, 1.0);

            builder.comment("").comment("Gram Prime / 格拉姆Prime");
            attackDamageGramPrime = builder.defineInRange("attackDamageGramPrime", 92.0, 0.0, Double.MAX_VALUE);
            attackSpeedGramPrime = builder.defineInRange("attackSpeedGramPrime", 0.7, 0.0, Double.MAX_VALUE);
            movementSpeedGramPrime = builder.defineInRange("movementSpeedGramPrime", -0.15, -1.0, 1.0);

            builder.comment("").comment("Sancti Magistar / 圣洁执法者");
            attackDamageSanctiMagistar = builder.defineInRange("attackDamageSanctiMagistar", 72.0, 0.0, Double.MAX_VALUE);
            attackSpeedSanctiMagistar = builder.defineInRange("attackSpeedSanctiMagistar", 0.85, 0.0, Double.MAX_VALUE);
            movementSpeedSanctiMagistar = builder.defineInRange("movementSpeedSanctiMagistar", -0.075, -1.0, 1.0);

            builder.comment("").comment("Destreza Prime / 技巧之剑Prime");
            attackDamageDestrezaPrime = builder.defineInRange("attackDamageDestrezaPrime", 48.0, 0.0, Double.MAX_VALUE);
            attackSpeedDestrezaPrime = builder.defineInRange("attackSpeedDestrezaPrime", 1.4, 0.0, Double.MAX_VALUE);
            movementSpeedDestrezaPrime = builder.defineInRange("movementSpeedDestrezaPrime", 0.125, -1.0, 1.0);

            builder.comment("").comment("Prisma Veritux / 棱晶真理巨剑");
            attackDamagePrismaVeritux = builder.defineInRange("attackDamagePrismaVeritux", 200.0, 0.0, Double.MAX_VALUE);
            attackSpeedPrismaVeritux = builder.defineInRange("attackSpeedPrismaVeritux", 0.45, 0.0, Double.MAX_VALUE);
            movementSpeedPrismaVeritux = builder.defineInRange("movementSpeedPrismaVeritux", -0.6, -1.0, 1.0);

            builder.comment("").comment("Machete / 马谢特砍刀");
            attackDamageMachete = builder.defineInRange("attackDamageMachete", 64.0, 0.0, Double.MAX_VALUE);
            attackSpeedMachete = builder.defineInRange("attackSpeedMachete", 1.55, 0.0, Double.MAX_VALUE);
            movementSpeedMachete = builder.defineInRange("movementSpeedMachete", 0.025, -1.0, 1.0);

            builder.comment("").comment("Kuva Ghoulsaw / 赤毒尸鬼电锯");
            attackDamageKuvaGhoulsaw = builder.defineInRange("attackDamageKuvaGhoulsaw", 76.0, 0.0, Double.MAX_VALUE);
            attackSpeedKuvaGhoulsaw = builder.defineInRange("attackSpeedKuvaGhoulsaw", 1.2, 0.0, Double.MAX_VALUE);
            movementSpeedKuvaGhoulsaw = builder.defineInRange("movementSpeedKuvaGhoulsaw", 0.015, -1.0, 1.0);

            builder.comment("").comment("Caustacyst / 灼蚀变体镰");
            attackDamageCaustacyst = builder.defineInRange("attackDamageCaustacyst", 56.0, 0.0, Double.MAX_VALUE);
            attackSpeedCaustacyst = builder.defineInRange("attackSpeedCaustacyst", 1.3, 0.0, Double.MAX_VALUE);
            movementSpeedCaustacyst = builder.defineInRange("movementSpeedCaustacyst", 0.125, -1.0, 1.0);

            builder.pop();
        }
    }

    /**
     * 配置重新加载事件处理
     *
     * <p>配置加载/重载后让 {@link MagicDamageClassifier} 的解析缓存失效，
     * 下一次伤害判定时按新配置重建。</p>
     *
     * <p>三份配置文件的加载、重载、卸载都会调到这里。</p>
     */
    public static void onConfigReload(String fileName, pers.roinflam.kuvalich.mc112.config.ModConfig.Type type) {
        MagicDamageClassifier.invalidateCache();
        // 挖矿倍率的白/黑名单是解析成 ResourceLocation 后缓存的，配置改了要重解析
        OreDropRules.invalidateCache();

        // 模组原型池：ModuleRegistryHelper#register 在建表时就把
        //    moduleAttributeMultiplier / keyAttributeMultiplier 乘进了每个原型的 NBT，
        //    disabledModuleTypes 也是那时做的取舍。不重建的话这三条配置改完要重启才生效，
        //    而其余配置靠 ForgeConfigSpec.ConfigValue#get() 本身就是热的（重载时 Forge 会清掉 cachedValue）。
        //
        //    只在 COMMON 配置变动时重建：三份配置里只有 kuvalich-common / kuvalich-modules
        //    带这几条，kuvalich-tooltip 是纯观感项，没必要为它拆掉整个池子。
        if (type == pers.roinflam.kuvalich.mc112.config.ModConfig.Type.COMMON) {
            WeaponCommonModule.invalidateModuleList();
            WeaponUncommonModule.invalidateModuleList();
            WeaponRareModule.invalidateModuleList();
            WeaponPrimeModule.invalidateModuleList();
            WarframeCommonModule.invalidateModuleList();
            WarframeUncommonModule.invalidateModuleList();
            WarframeRareModule.invalidateModuleList();
            WarframePrimeModule.invalidateModuleList();
        }
    }
}
