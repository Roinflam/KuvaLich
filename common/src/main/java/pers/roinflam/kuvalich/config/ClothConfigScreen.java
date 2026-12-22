package pers.roinflam.kuvalich.config;

import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import pers.roinflam.kuvalich.module.weapon.MagicDamageClassifier;

import java.util.Arrays;

/**
 * Cloth Config 配置界面构建类
 * <p>
 * 使用 Cloth Config API 构建赤毒玄骸模组的可视化配置界面。
 * 所有配置分类和条目均在此类中定义。
 * </p>
 *
 * @author RoinFlam
 */
public class ClothConfigScreen {

    /**
     * 创建配置界面
     *
     * @param parent 父屏幕（返回时跳转的目标）
     * @return 构建完成的配置屏幕
     */
    public static Screen createConfigScreen(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("config.kuvalich.title"))
                .setSavingRunnable(() -> {
                    ModConfig.COMMON_CONFIG.save();
                    ModuleConfig.MODULE_CONFIG.save();
                    // 面板配置是独立的 CLIENT spec，要单独存
                    TooltipConfig.CLIENT_CONFIG.save();
                    // 这几份客户端配置读的是缓存，不等文件监视器重载，存完当场刷新
                    net.minecraftforge.fml.config.ModConfig.Type client = net.minecraftforge.fml.config.ModConfig.Type.CLIENT;
                    GuideDisplayConfig.onGuideDisplayConfigReloading(null, client);
                    EffectsDisplayConfig.onEffectsDisplayConfigReloading(null, client);
                    HoverCardConfig.onHoverCardConfigReloading(null, client);
                });

        ConfigEntryBuilder entryBuilder = builder.entryBuilder();

        // ═══════════════════════════════════════════════════════════════
        // 调试设置
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory debugCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.debug"));

        debugCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.enableDetailedLogging"),
                        ModConfig.KUVA_LICH.enableDetailedLogging.get())
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.kuvalich.enableDetailedLogging.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.enableDetailedLogging::set)
                .build());

        // ===== 挖矿倍率 =====
        debugCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.enableOreDropMultiplier"),
                        ModConfig.KUVA_LICH.enableOreDropMultiplier.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.kuvalich.enableOreDropMultiplier.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.enableOreDropMultiplier::set)
                .build());

        debugCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.oreDropEffectMultiplier"),
                        ModConfig.KUVA_LICH.oreDropEffectMultiplier.get())
                .setDefaultValue(100.0)
                .setMin(0.0).setMax(1000.0)
                .setTooltip(Component.translatable("config.kuvalich.oreDropEffectMultiplier.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.oreDropEffectMultiplier::set)
                .build());
        debugCategory.addEntry(strList(entryBuilder, "oreDropWhitelist", ModConfig.KUVA_LICH.oreDropWhitelist, null));
        debugCategory.addEntry(strList(entryBuilder, "oreDropBlacklist", ModConfig.KUVA_LICH.oreDropBlacklist, null));

        // ═══════════════════════════════════════════════════════════════
        // 护盾系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory shieldCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.shield"));

        shieldCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.shieldCapMultiplier"),
                        ModConfig.KUVA_LICH.shieldCapMultiplier.get())
                .setDefaultValue(0.5)
                .setMin(0.0)
                .setMax(10.0)
                .setTooltip(Component.translatable("config.kuvalich.shieldCapMultiplier.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.shieldCapMultiplier::set)
                .build());

        // ═══════════════════════════════════════════════════════════════
        // 物品没收系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory confiscationCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.confiscation"));

        confiscationCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.confiscationChance"),
                        ModConfig.KUVA_LICH.confiscationChance.get())
                .setDefaultValue(1.0)
                .setMin(0.0)
                .setMax(100.0)
                .setTooltip(Component.translatable("config.kuvalich.confiscationChance.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.confiscationChance::set)
                .build());

        confiscationCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.maxConfiscatedItems"),
                        ModConfig.KUVA_LICH.maxConfiscatedItems.get())
                .setDefaultValue(128)
                .setMin(0)
                .setMax(1024)
                .setTooltip(Component.translatable("config.kuvalich.maxConfiscatedItems.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.maxConfiscatedItems::set)
                .build());
        confiscationCategory.addEntry(intIn(entryBuilder, "inboxLoginDelayTicks",
                ModConfig.KUVA_LICH.inboxLoginDelayTicks, 200, 20, 6000));

        confiscationCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.requiemUltimatumDropChance"),
                        ModConfig.KUVA_LICH.requiemUltimatumDropChance.get())
                .setDefaultValue(25.0)
                .setMin(0.0)
                .setMax(100.0)
                .setTooltip(Component.translatable("config.kuvalich.requiemUltimatumDropChance.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.requiemUltimatumDropChance::set)
                .build());
        confiscationCategory.addEntry(dblIn(entryBuilder, "firstStrikeMaxMultiplier",
                ModConfig.KUVA_LICH.firstStrikeMaxMultiplier, 0.0, 0.0, 1000.0));

        // ═══════════════════════════════════════════════════════════════
        // 解密进度系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory decryptionCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.decryption"));

        decryptionCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.minDecryptionProgress"),
                        ModConfig.KUVA_LICH.minDecryptionProgress.get())
                .setDefaultValue(6)
                .setMin(0)
                .setTooltip(Component.translatable("config.kuvalich.minDecryptionProgress.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.minDecryptionProgress::set)
                .build());

        decryptionCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.maxDecryptionProgress"),
                        ModConfig.KUVA_LICH.maxDecryptionProgress.get())
                .setDefaultValue(19)
                .setMin(0)
                .setTooltip(Component.translatable("config.kuvalich.maxDecryptionProgress.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.maxDecryptionProgress::set)
                .build());

        decryptionCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.firstStage"),
                        ModConfig.KUVA_LICH.firstStage.get())
                .setDefaultValue(60)
                .setMin(1)
                .setTooltip(Component.translatable("config.kuvalich.firstStage.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.firstStage::set)
                .build());

        decryptionCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.secondStage"),
                        ModConfig.KUVA_LICH.secondStage.get())
                .setDefaultValue(84)
                .setMin(1)
                .setTooltip(Component.translatable("config.kuvalich.secondStage.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.secondStage::set)
                .build());

        decryptionCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.thirdStage"),
                        ModConfig.KUVA_LICH.thirdStage.get())
                .setDefaultValue(120)
                .setMin(1)
                .setTooltip(Component.translatable("config.kuvalich.thirdStage.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.thirdStage::set)
                .build());

        decryptionCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.masterPotionMultiplier"),
                        ModConfig.KUVA_LICH.masterPotionMultiplier.get())
                .setDefaultValue(3.0)
                .setMin(1.0)
                .setTooltip(Component.translatable("config.kuvalich.masterPotionMultiplier.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.masterPotionMultiplier::set)
                .build());

        // ═══════════════════════════════════════════════════════════════
        // 怜悯之击
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory mercyCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.mercy"));
        ModConfig.KuvaLichConfig k = ModConfig.KUVA_LICH;

        mercyCategory.addEntry(bool(entryBuilder, "mercyEnabled", k.mercyEnabled, true));
        mercyCategory.addEntry(bool(entryBuilder, "mercyThralls", k.mercyThralls, true));
        mercyCategory.addEntry(intIn(entryBuilder, "mercyDownedSeconds", k.mercyDownedSeconds, 20, 10, 600));
        mercyCategory.addEntry(dblIn(entryBuilder, "mercyReach", k.mercyReach, 3.0, 1.5, 6.0));
        mercyCategory.addEntry(intIn(entryBuilder, "mercyResumeFloorSeconds", k.mercyResumeFloorSeconds, 5, 0, 60));
        mercyCategory.addEntry(intIn(entryBuilder, "oullDropChance", k.oullDropChance, 25, 0, 100));
        mercyCategory.addEntry(dblIn(entryBuilder, "lichShieldRatio", k.lichShieldRatio, 1.0, 0.0, 10.0));
        mercyCategory.addEntry(intIn(entryBuilder, "lichShieldDelaySeconds", k.lichShieldDelaySeconds, 10, 0, 600));
        mercyCategory.addEntry(dblIn(entryBuilder, "lichShieldBrokenDelayMultiplier", k.lichShieldBrokenDelayMultiplier,
                3.0, 1.0, 10.0));
        mercyCategory.addEntry(dblIn(entryBuilder, "lichShieldRegenPercent", k.lichShieldRegenPercent, 1.0, 0.0, 100.0));

        // ═══════════════════════════════════════════════════════════════
        // 专属玄骸：怒气 → 登场 → 狩猎 → 离场，再加几项杂项
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory lichCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.lich"));

        lichCategory.addEntry(dblIn(entryBuilder, "lichRageOnlineMinutes", k.lichRageOnlineMinutes, 20.0, 0.0, 600.0));
        lichCategory.addEntry(dblIn(entryBuilder, "lichRagePerThrallExecution", k.lichRagePerThrallExecution, 0.08, 0.0, 1.0));
        lichCategory.addEntry(dblIn(entryBuilder, "lichRagePerProgressPoint", k.lichRagePerProgressPoint, 0.002, 0.0, 1.0));
        lichCategory.addEntry(dblIn(entryBuilder, "lichRagePerClueRevealed", k.lichRagePerClueRevealed, 0.25, 0.0, 1.0));
        lichCategory.addEntry(dblIn(entryBuilder, "lichBirthRage", k.lichBirthRage, 0.0, 0.0, 1.0));
        lichCategory.addEntry(dblIn(entryBuilder, "lichMigrationRage", k.lichMigrationRage, 0.35, 0.0, 1.0));
        lichCategory.addEntry(intIn(entryBuilder, "lichArrivalDelayMinSeconds", k.lichArrivalDelayMinSeconds, 30, 0, 3600));
        lichCategory.addEntry(intIn(entryBuilder, "lichArrivalDelayMaxSeconds", k.lichArrivalDelayMaxSeconds, 90, 0, 3600));
        lichCategory.addEntry(dblIn(entryBuilder, "lichCooldownMinutes", k.lichCooldownMinutes, 8.0, 0.0, 600.0));
        lichCategory.addEntry(intIn(entryBuilder, "lichCommLeadTicks", k.lichCommLeadTicks, 40, 0, 200));
        lichCategory.addEntry(intIn(entryBuilder, "lichSpawnMinDistance", k.lichSpawnMinDistance, 24, 8, 96));
        lichCategory.addEntry(intIn(entryBuilder, "lichSpawnMaxDistance", k.lichSpawnMaxDistance, 40, 8, 96));
        lichCategory.addEntry(intIn(entryBuilder, "lichLeashDistance", k.lichLeashDistance, 128, 32, 512));
        lichCategory.addEntry(intIn(entryBuilder, "lichIdleDepartSeconds", k.lichIdleDepartSeconds, 300, 0, 3600));
        lichCategory.addEntry(intIn(entryBuilder, "lichRepositionSeconds", k.lichRepositionSeconds, 30, 0, 600));
        lichCategory.addEntry(intIn(entryBuilder, "lichRepositionMax", k.lichRepositionMax, 3, 0, 20));
        lichCategory.addEntry(intIn(entryBuilder, "lichLoginGraceSeconds", k.lichLoginGraceSeconds, 60, 0, 600));
        lichCategory.addEntry(entryBuilder.startStrList(
                        Component.translatable("config.kuvalich.lichHuntDimensions"),
                        new java.util.ArrayList<>(k.lichHuntDimensions.get()))
                .setDefaultValue(java.util.List.of("minecraft:overworld"))
                .setTooltip(Component.translatable("config.kuvalich.lichHuntDimensions.tooltip"))
                .setSaveConsumer(k.lichHuntDimensions::set)
                .build());
        lichCategory.addEntry(bool(entryBuilder, "lichHuntCreative", k.lichHuntCreative, false));
        lichCategory.addEntry(dblIn(entryBuilder, "lichRandomTauntMinutes", k.lichRandomTauntMinutes, 8.0, 0.0, 600.0));
        lichCategory.addEntry(dblIn(entryBuilder, "lichRandomTauntChance", k.lichRandomTauntChance, 0.25, 0.0, 1.0));
        lichCategory.addEntry(entryBuilder.startEnumSelector(
                        Component.translatable("config.kuvalich.lichCommChatEcho"),
                        ModConfig.KuvaLichConfig.LichCommEcho.class, k.lichCommChatEcho.get())
                .setDefaultValue(ModConfig.KuvaLichConfig.LichCommEcho.IMPORTANT)
                .setEnumNameProvider(e -> Component.translatable("config.kuvalich.lichCommChatEcho."
                        + e.name().toLowerCase(java.util.Locale.ROOT)))
                .setTooltip(Component.translatable("config.kuvalich.lichCommChatEcho.tooltip"))
                .setSaveConsumer(k.lichCommChatEcho::set)
                .build());
        lichCategory.addEntry(bool(entryBuilder, "lichVariedTraits", k.lichVariedTraits, true));
        lichCategory.addEntry(dblIn(entryBuilder, "lichRankHealthStep", k.lichRankHealthStep, 0.15, 0.0, 1.0));
        lichCategory.addEntry(bool(entryBuilder, "lichWildAllowed", k.lichWildAllowed, true));
        lichCategory.addEntry(bool(entryBuilder, "lichPurgeLegacy", k.lichPurgeLegacy, true));
        lichCategory.addEntry(dblIn(entryBuilder, "lichEphemeraChance", k.lichEphemeraChance, 0.2, 0.0, 1.0));
        lichCategory.addEntry(bool(entryBuilder, "lichEphemeraBackfill", k.lichEphemeraBackfill, true));
        lichCategory.addEntry(bool(entryBuilder, "convertEnabled", k.convertEnabled, true));
        lichCategory.addEntry(intIn(entryBuilder, "convertChoiceSeconds", k.convertChoiceSeconds, 10, 3, 30));
        lichCategory.addEntry(intIn(entryBuilder, "allyRosterSize", k.allyRosterSize, 3, 1, 8));
        lichCategory.addEntry(bool(entryBuilder, "allyEnabled", k.allyEnabled, true));
        lichCategory.addEntry(dblIn(entryBuilder, "allyAssistChance", k.allyAssistChance, 0.25, 0.0, 1.0));
        lichCategory.addEntry(dblIn(entryBuilder, "allyTriggerHealthRatio", k.allyTriggerHealthRatio, 0.3, 0.05, 0.95));
        lichCategory.addEntry(intIn(entryBuilder, "allyRetrySeconds", k.allyRetrySeconds, 30, 1, 600));
        lichCategory.addEntry(intIn(entryBuilder, "allyCooldownMinutes", k.allyCooldownMinutes, 10, 0, 1440));
        lichCategory.addEntry(intIn(entryBuilder, "allyMaxStaySeconds", k.allyMaxStaySeconds, 120, 10, 3600));
        lichCategory.addEntry(intIn(entryBuilder, "allyMaxActive", k.allyMaxActive, 6, 0, 1000));
        lichCategory.addEntry(dblIn(entryBuilder, "allyHealthScale", k.allyHealthScale, 1.0, 0.05, 100.0));
        lichCategory.addEntry(dblIn(entryBuilder, "allyDamageScale", k.allyDamageScale, 1.0, 0.0, 100.0));

        // ═══════════════════════════════════════════════════════════════
        // 伤害系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory damageCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.damage"));

        damageCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.damageDisplay"),
                        ModConfig.KUVA_LICH.damageDisplay.get())
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.kuvalich.damageDisplay.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.damageDisplay::set)
                .build());

        damageCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.enableDamageNumbers"),
                        ModConfig.KUVA_LICH.enableDamageNumbers.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.kuvalich.enableDamageNumbers.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.enableDamageNumbers::set)
                .build());

        damageCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.mergeDamageNumbers"),
                        ModConfig.KUVA_LICH.mergeDamageNumbers.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.kuvalich.mergeDamageNumbers.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.mergeDamageNumbers::set)
                .build());

        damageCategory.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.mergeDamageWindowMs"),
                        ModConfig.KUVA_LICH.mergeDamageWindowMs.get())
                .setDefaultValue(200)
                .setMin(0)
                .setMax(2000)
                .setTooltip(Component.translatable("config.kuvalich.mergeDamageWindowMs.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.mergeDamageWindowMs::set)
                .build());

        damageCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.damageNumberScale"),
                        ModConfig.KUVA_LICH.damageNumberScale.get())
                .setDefaultValue(1.0D)
                .setMin(0.1D)
                .setMax(5.0D)
                .setTooltip(Component.translatable("config.kuvalich.damageNumberScale.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.damageNumberScale::set)
                .build());

        damageCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.enableTrueDamage"),
                        ModConfig.KUVA_LICH.enableTrueDamage.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.kuvalich.enableTrueDamage.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.enableTrueDamage::set)
                .build());

        damageCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.battleBoost"),
                        ModConfig.KUVA_LICH.battleBoost.get())
                .setDefaultValue(0.075)
                .setMin(0.0)
                .setTooltip(Component.translatable("config.kuvalich.battleBoost.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.battleBoost::set)
                .build());

        damageCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.reducedDamage"),
                        ModConfig.KUVA_LICH.reducedDamage.get())
                .setDefaultValue(0.0)
                .setMin(0.0)
                .setTooltip(Component.translatable("config.kuvalich.reducedDamage.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.reducedDamage::set)
                .build());

        damageCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.increaseDamage"),
                        ModConfig.KUVA_LICH.increaseDamage.get())
                .setDefaultValue(0.25)
                .setMin(0.0)
                .setTooltip(Component.translatable("config.kuvalich.increaseDamage.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.increaseDamage::set)
                .build());

        damageCategory.addEntry(intIn(entryBuilder, "splashMaxTargets",
                ModConfig.KUVA_LICH.splashMaxTargets, 16, 0, 1024));

        // ===== 元素伤害倍率 / Element Damage Multipliers =====

        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.elementFireDamageMultiplier"), ModConfig.KUVA_LICH.elementFireDamageMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.elementFireDamageMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.elementFireDamageMultiplier::set).build());
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.elementPoisonDamageMultiplier"), ModConfig.KUVA_LICH.elementPoisonDamageMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.elementPoisonDamageMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.elementPoisonDamageMultiplier::set).build());
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.elementSlashDamageMultiplier"), ModConfig.KUVA_LICH.elementSlashDamageMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.elementSlashDamageMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.elementSlashDamageMultiplier::set).build());
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.elementGasDamageMultiplier"), ModConfig.KUVA_LICH.elementGasDamageMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.elementGasDamageMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.elementGasDamageMultiplier::set).build());
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.elementElectricityDamageMultiplier"), ModConfig.KUVA_LICH.elementElectricityDamageMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.elementElectricityDamageMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.elementElectricityDamageMultiplier::set).build());
        damageCategory.addEntry(intIn(entryBuilder, "electricChainTargets", ModConfig.KUVA_LICH.electricChainTargets, 6, 0, 16));
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.electricChainRadius"), ModConfig.KUVA_LICH.electricChainRadius.get()).setDefaultValue(3.0).setMin(0.0).setMax(16.0).setTooltip(Component.translatable("config.kuvalich.electricChainRadius.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.electricChainRadius::set).build());
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.electricChainDamage"), ModConfig.KUVA_LICH.electricChainDamage.get()).setDefaultValue(0.5).setMin(0.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.electricChainDamage.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.electricChainDamage::set).build());
        damageCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.elementExplosionDamageMultiplier"), ModConfig.KUVA_LICH.elementExplosionDamageMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.elementExplosionDamageMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.elementExplosionDamageMultiplier::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 武器等级系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory weaponLevelCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.weaponLevel"));

        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.benchmarkLevel"), ModConfig.KUVA_LICH.benchmarkLevel.get()).setDefaultValue(45).setMin(0).setTooltip(Component.translatable("config.kuvalich.benchmarkLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.benchmarkLevel::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.baseMinimumLevel"), ModConfig.KUVA_LICH.baseMinimumLevel.get()).setDefaultValue(10).setMin(0).setTooltip(Component.translatable("config.kuvalich.baseMinimumLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.baseMinimumLevel::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.baseMaximumLevel"), ModConfig.KUVA_LICH.baseMaximumLevel.get()).setDefaultValue(25).setMin(0).setTooltip(Component.translatable("config.kuvalich.baseMaximumLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.baseMaximumLevel::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.minimumLevelCapIncrease"), ModConfig.KUVA_LICH.minimumLevelCapIncrease.get()).setDefaultValue(6).setMin(0).setTooltip(Component.translatable("config.kuvalich.minimumLevelCapIncrease.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.minimumLevelCapIncrease::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maximumLevelCapIncrease"), ModConfig.KUVA_LICH.maximumLevelCapIncrease.get()).setDefaultValue(12).setMin(0).setTooltip(Component.translatable("config.kuvalich.maximumLevelCapIncrease.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maximumLevelCapIncrease::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.minimumLevel"), ModConfig.KUVA_LICH.minimumLevel.get()).setDefaultValue(25).setMin(0).setTooltip(Component.translatable("config.kuvalich.minimumLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.minimumLevel::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maximumLevel"), ModConfig.KUVA_LICH.maximumLevel.get()).setDefaultValue(60).setMin(0).setTooltip(Component.translatable("config.kuvalich.maximumLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maximumLevel::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.upgradeMultiplier"), ModConfig.KUVA_LICH.upgradeMultiplier.get()).setDefaultValue(0.1).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.upgradeMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.upgradeMultiplier::set).build());
        weaponLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.upgradeLimit"), ModConfig.KUVA_LICH.upgradeLimit.get()).setDefaultValue(9999).setMin(0).setTooltip(Component.translatable("config.kuvalich.upgradeLimit.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.upgradeLimit::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 武器击杀叠层系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory weaponStackCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.weaponStack"));

        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.weaponStackDecayTicks"), ModConfig.KUVA_LICH.weaponStackDecayTicks.get()).setDefaultValue(200).setMin(20).setMax(6000).setTooltip(Component.translatable("config.kuvalich.weaponStackDecayTicks.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.weaponStackDecayTicks::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksBaseDamage"), ModConfig.KUVA_LICH.maxStacksBaseDamage.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksBaseDamage.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksBaseDamage::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksMultishot"), ModConfig.KUVA_LICH.maxStacksMultishot.get()).setDefaultValue(5).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksMultishot.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksMultishot::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksMeleeCritMult"), ModConfig.KUVA_LICH.maxStacksMeleeCritMult.get()).setDefaultValue(4).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksMeleeCritMult.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksMeleeCritMult::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksTriggerChance"), ModConfig.KUVA_LICH.maxStacksTriggerChance.get()).setDefaultValue(4).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksTriggerChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksTriggerChance::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksAttackRange"), ModConfig.KUVA_LICH.maxStacksAttackRange.get()).setDefaultValue(5).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksAttackRange.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksAttackRange::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksAttackSpeed"), ModConfig.KUVA_LICH.maxStacksAttackSpeed.get()).setDefaultValue(5).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksAttackSpeed.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksAttackSpeed::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksBurstingRadius"), ModConfig.KUVA_LICH.maxStacksBurstingRadius.get()).setDefaultValue(5).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksBurstingRadius.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksBurstingRadius::set).build());
        weaponStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksFiringRate"), ModConfig.KUVA_LICH.maxStacksFiringRate.get()).setDefaultValue(10).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksFiringRate.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksFiringRate::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 战甲击杀叠层系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory warframeStackCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.warframeStack"));

        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.warframeStackDecayTicks"), ModConfig.KUVA_LICH.warframeStackDecayTicks.get()).setDefaultValue(400).setMin(20).setMax(6000).setTooltip(Component.translatable("config.kuvalich.warframeStackDecayTicks.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.warframeStackDecayTicks::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksHealth"), ModConfig.KUVA_LICH.maxStacksHealth.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksHealth.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksHealth::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksShield"), ModConfig.KUVA_LICH.maxStacksShield.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksShield.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksShield::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksArmor"), ModConfig.KUVA_LICH.maxStacksArmor.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksArmor.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksArmor::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksSprintSpeed"), ModConfig.KUVA_LICH.maxStacksSprintSpeed.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksSprintSpeed.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksSprintSpeed::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksShieldRecoveryRate"), ModConfig.KUVA_LICH.maxStacksShieldRecoveryRate.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksShieldRecoveryRate.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksShieldRecoveryRate::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksShieldRecoveryDelay"), ModConfig.KUVA_LICH.maxStacksShieldRecoveryDelay.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksShieldRecoveryDelay.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksShieldRecoveryDelay::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksFireProtection"), ModConfig.KUVA_LICH.maxStacksFireProtection.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksFireProtection.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksFireProtection::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksElectricProtection"), ModConfig.KUVA_LICH.maxStacksElectricProtection.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksElectricProtection.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksElectricProtection::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksHomologousProtection"), ModConfig.KUVA_LICH.maxStacksHomologousProtection.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksHomologousProtection.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksHomologousProtection::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksResponseRate"), ModConfig.KUVA_LICH.maxStacksResponseRate.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksResponseRate.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksResponseRate::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksItemDropMultiplier"), ModConfig.KUVA_LICH.maxStacksItemDropMultiplier.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksItemDropMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksItemDropMultiplier::set).build());
        warframeStackCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.maxStacksDiggingSpeed"), ModConfig.KUVA_LICH.maxStacksDiggingSpeed.get()).setDefaultValue(20).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.maxStacksDiggingSpeed.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.maxStacksDiggingSpeed::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 实体生成
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory spawnCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.spawn"));
        // 玄骸不再自然生成：配置里那几项玄骸生成设置只为老配置文件读得进来才留着，这里不再列出

        // 奴仆也不再自然生成：kuvaSlave* 那几项同样只为老配置文件读得进来才留着，换成幼体和奴仆小队
        ModConfig.KuvaLichConfig sk = ModConfig.KUVA_LICH;
        spawnCategory.addEntry(bool(entryBuilder, "larvlingEnabled", sk.larvlingEnabled, true));
        spawnCategory.addEntry(dblIn(entryBuilder, "larvlingIntervalMinMinutes", sk.larvlingIntervalMinMinutes, 10.0, 0.5, 600.0));
        spawnCategory.addEntry(dblIn(entryBuilder, "larvlingIntervalMaxMinutes", sk.larvlingIntervalMaxMinutes, 20.0, 0.5, 600.0));
        spawnCategory.addEntry(intIn(entryBuilder, "larvlingDownedSeconds", sk.larvlingDownedSeconds, 30, 10, 600));
        spawnCategory.addEntry(dimensions(entryBuilder, "larvlingDimensions", sk.larvlingDimensions));
        spawnCategory.addEntry(bool(entryBuilder, "thrallSquadEnabled", sk.thrallSquadEnabled, true));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadIntervalMinSeconds", sk.thrallSquadIntervalMinSeconds, 180, 5, 3600));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadIntervalMaxSeconds", sk.thrallSquadIntervalMaxSeconds, 300, 5, 3600));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadSizeMin", sk.thrallSquadSizeMin, 1, 1, 8));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadSizeMax", sk.thrallSquadSizeMax, 2, 1, 8));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadMaxNearby", sk.thrallSquadMaxNearby, 4, 1, 32));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadRadius", sk.thrallSquadRadius, 48, 16, 128));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadMaxPerHour", sk.thrallSquadMaxPerHour, 20, 0, 1000));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadSpawnSafeRadius", sk.thrallSquadSpawnSafeRadius, 200, 0, 100000));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadResumeDelaySeconds", sk.thrallSquadResumeDelaySeconds, 30, 0, 3600));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallSquadRetrySeconds", sk.thrallSquadRetrySeconds, 15, 1, 600));
        spawnCategory.addEntry(dimensions(entryBuilder, "thrallSquadDimensions", sk.thrallSquadDimensions));
        spawnCategory.addEntry(intIn(entryBuilder, "thrallProgressShareRange", sk.thrallProgressShareRange, 48, 0, 256));

        // ═══════════════════════════════════════════════════════════════
        // 矿石生成配置
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory oreGenCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.oreGen"));

        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.requiemOreVeinCount"), ModConfig.ORE_GEN.requiemOreVeinCount.get()).setDefaultValue(8).setMin(0).setMax(256).setTooltip(Component.translatable("config.kuvalich.requiemOreVeinCount.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.requiemOreVeinCount::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.requiemOreVeinSize"), ModConfig.ORE_GEN.requiemOreVeinSize.get()).setDefaultValue(4).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.requiemOreVeinSize.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.requiemOreVeinSize::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.requiemOreMinHeight"), ModConfig.ORE_GEN.requiemOreMinHeight.get()).setDefaultValue(-64).setMin(-64).setMax(320).setTooltip(Component.translatable("config.kuvalich.requiemOreMinHeight.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.requiemOreMinHeight::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.requiemOreMaxHeight"), ModConfig.ORE_GEN.requiemOreMaxHeight.get()).setDefaultValue(28).setMin(-64).setMax(320).setTooltip(Component.translatable("config.kuvalich.requiemOreMaxHeight.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.requiemOreMaxHeight::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.experienceOreVeinCount"), ModConfig.ORE_GEN.experienceOreVeinCount.get()).setDefaultValue(16).setMin(0).setMax(256).setTooltip(Component.translatable("config.kuvalich.experienceOreVeinCount.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.experienceOreVeinCount::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.experienceOreVeinSize"), ModConfig.ORE_GEN.experienceOreVeinSize.get()).setDefaultValue(4).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.experienceOreVeinSize.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.experienceOreVeinSize::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.experienceOreMinHeight"), ModConfig.ORE_GEN.experienceOreMinHeight.get()).setDefaultValue(-64).setMin(-64).setMax(320).setTooltip(Component.translatable("config.kuvalich.experienceOreMinHeight.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.experienceOreMinHeight::set).build());
        oreGenCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.experienceOreMaxHeight"), ModConfig.ORE_GEN.experienceOreMaxHeight.get()).setDefaultValue(128).setMin(-64).setMax(320).setTooltip(Component.translatable("config.kuvalich.experienceOreMaxHeight.tooltip")).setSaveConsumer(ModConfig.ORE_GEN.experienceOreMaxHeight::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 灭骸附魔掉落概率
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory oreDropsCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.oreDrops"));

        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.expMultiplier"), ModConfig.KUVA_LICH.expMultiplier.get()).setDefaultValue(10).setMin(1).setMax(100).setTooltip(Component.translatable("config.kuvalich.expMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.expMultiplier::set).build());
        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.cardDropChanceWithEnchant"), ModConfig.KUVA_LICH.cardDropChanceWithEnchant.get()).setDefaultValue(100).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.cardDropChanceWithEnchant.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.cardDropChanceWithEnchant::set).build());
        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.baseCardDropChance"), ModConfig.KUVA_LICH.baseCardDropChance.get()).setDefaultValue(25).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.baseCardDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.baseCardDropChance::set).build());
        oreDropsCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.fortuneReductionPerLevel"), ModConfig.KUVA_LICH.fortuneReductionPerLevel.get()).setDefaultValue(2.5).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.fortuneReductionPerLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.fortuneReductionPerLevel::set).build());
        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.minCardDropChance"), ModConfig.KUVA_LICH.minCardDropChance.get()).setDefaultValue(5).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.minCardDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.minCardDropChance::set).build());
        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.commonModuleDropChance"), ModConfig.KUVA_LICH.commonModuleDropChance.get()).setDefaultValue(20).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.commonModuleDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.commonModuleDropChance::set).build());
        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.uncommonModuleDropChance"), ModConfig.KUVA_LICH.uncommonModuleDropChance.get()).setDefaultValue(10).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.uncommonModuleDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.uncommonModuleDropChance::set).build());
        oreDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.rareModuleDropChance"), ModConfig.KUVA_LICH.rareModuleDropChance.get()).setDefaultValue(5).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.rareModuleDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.rareModuleDropChance::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 赤毒奴仆掉落战利品
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory slaveDropsCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.slaveDrops"));

        slaveDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.slaveKuvaDropChance"), ModConfig.KUVA_LICH.slaveKuvaDropChance.get()).setDefaultValue(25).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.slaveKuvaDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.slaveKuvaDropChance::set).build());
        slaveDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.slaveKuvaMinAmount"), ModConfig.KUVA_LICH.slaveKuvaMinAmount.get()).setDefaultValue(1).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.slaveKuvaMinAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.slaveKuvaMinAmount::set).build());
        slaveDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.slaveKuvaMaxAmount"), ModConfig.KUVA_LICH.slaveKuvaMaxAmount.get()).setDefaultValue(4).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.slaveKuvaMaxAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.slaveKuvaMaxAmount::set).build());
        slaveDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.slaveRivenSliverDropChance"), ModConfig.KUVA_LICH.slaveRivenSliverDropChance.get()).setDefaultValue(5).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.slaveRivenSliverDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.slaveRivenSliverDropChance::set).build());
        slaveDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.slaveRequiemGemBaseChance"), ModConfig.KUVA_LICH.slaveRequiemGemBaseChance.get()).setDefaultValue(33).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.slaveRequiemGemBaseChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.slaveRequiemGemBaseChance::set).build());
        slaveDropsCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.slaveRequiemGemLootingBonus"), ModConfig.KUVA_LICH.slaveRequiemGemLootingBonus.get()).setDefaultValue(2.5).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.slaveRequiemGemLootingBonus.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.slaveRequiemGemLootingBonus::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 赤毒玄骸掉落战利品
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory masterDropsCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.masterDrops"));

        masterDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.masterKuvaMinAmount"), ModConfig.KUVA_LICH.masterKuvaMinAmount.get()).setDefaultValue(16).setMin(1).setMax(256).setTooltip(Component.translatable("config.kuvalich.masterKuvaMinAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.masterKuvaMinAmount::set).build());
        masterDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.masterKuvaMaxAmount"), ModConfig.KUVA_LICH.masterKuvaMaxAmount.get()).setDefaultValue(64).setMin(1).setMax(256).setTooltip(Component.translatable("config.kuvalich.masterKuvaMaxAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.masterKuvaMaxAmount::set).build());
        masterDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.masterRivenSliverMinAmount"), ModConfig.KUVA_LICH.masterRivenSliverMinAmount.get()).setDefaultValue(1).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.masterRivenSliverMinAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.masterRivenSliverMinAmount::set).build());
        masterDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.masterRivenSliverMaxAmount"), ModConfig.KUVA_LICH.masterRivenSliverMaxAmount.get()).setDefaultValue(3).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.masterRivenSliverMaxAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.masterRivenSliverMaxAmount::set).build());
        masterDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.masterPrimeModuleChance"), ModConfig.KUVA_LICH.masterPrimeModuleChance.get()).setDefaultValue(50).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.masterPrimeModuleChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.masterPrimeModuleChance::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 通用掉落设置
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory commonDropsCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.commonDrops"));

        commonDropsCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.moduleWeaponRatio"), ModConfig.KUVA_LICH.moduleWeaponRatio.get()).setDefaultValue(75).setMin(0).setMax(100).setTooltip(Component.translatable("config.kuvalich.moduleWeaponRatio.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.moduleWeaponRatio::set).build());

        commonDropsCategory.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.itemDropEffectMultiplier"),
                        ModConfig.KUVA_LICH.itemDropEffectMultiplier.get())
                .setDefaultValue(100.0)
                .setMin(0.0)
                .setMax(1000.0)
                .setTooltip(Component.translatable("config.kuvalich.itemDropEffectMultiplier.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.itemDropEffectMultiplier::set)
                .build());

        // ═══════════════════════════════════════════════════════════════
        // 赤毒武器配置
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory weaponAttributeCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.weaponAttribute"));

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attributeMultiplier"), ModConfig.KUVA_WEAPON.attributeMultiplier.get()).setDefaultValue(1.5).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attributeMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attributeMultiplier::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageKuvaShildeg"), ModConfig.KUVA_WEAPON.attackDamageKuvaShildeg.get()).setDefaultValue(88.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageKuvaShildeg.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageKuvaShildeg::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedKuvaShildeg"), ModConfig.KUVA_WEAPON.attackSpeedKuvaShildeg.get()).setDefaultValue(0.7).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedKuvaShildeg.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedKuvaShildeg::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedKuvaShildeg"), ModConfig.KUVA_WEAPON.movementSpeedKuvaShildeg.get()).setDefaultValue(-0.2).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedKuvaShildeg.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedKuvaShildeg::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamagePennant"), ModConfig.KUVA_WEAPON.attackDamagePennant.get()).setDefaultValue(56.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamagePennant.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamagePennant::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedPennant"), ModConfig.KUVA_WEAPON.attackSpeedPennant.get()).setDefaultValue(1.1).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedPennant.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedPennant::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedPennant"), ModConfig.KUVA_WEAPON.movementSpeedPennant.get()).setDefaultValue(0.025).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedPennant.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedPennant::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageGuandaoPrime"), ModConfig.KUVA_WEAPON.attackDamageGuandaoPrime.get()).setDefaultValue(32.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageGuandaoPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageGuandaoPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedGuandaoPrime"), ModConfig.KUVA_WEAPON.attackSpeedGuandaoPrime.get()).setDefaultValue(2.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedGuandaoPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedGuandaoPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedGuandaoPrime"), ModConfig.KUVA_WEAPON.movementSpeedGuandaoPrime.get()).setDefaultValue(0.075).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedGuandaoPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedGuandaoPrime::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageParacesis"), ModConfig.KUVA_WEAPON.attackDamageParacesis.get()).setDefaultValue(68.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageParacesis.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageParacesis::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedParacesis"), ModConfig.KUVA_WEAPON.attackSpeedParacesis.get()).setDefaultValue(0.9).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedParacesis.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedParacesis::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedParacesis"), ModConfig.KUVA_WEAPON.movementSpeedParacesis.get()).setDefaultValue(-0.1).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedParacesis.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedParacesis::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageArcaTitron"), ModConfig.KUVA_WEAPON.attackDamageArcaTitron.get()).setDefaultValue(76.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageArcaTitron.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageArcaTitron::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedArcaTitron"), ModConfig.KUVA_WEAPON.attackSpeedArcaTitron.get()).setDefaultValue(0.75).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedArcaTitron.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedArcaTitron::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedArcaTitron"), ModConfig.KUVA_WEAPON.movementSpeedArcaTitron.get()).setDefaultValue(-0.15).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedArcaTitron.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedArcaTitron::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageReaperPrime"), ModConfig.KUVA_WEAPON.attackDamageReaperPrime.get()).setDefaultValue(36.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageReaperPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageReaperPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedReaperPrime"), ModConfig.KUVA_WEAPON.attackSpeedReaperPrime.get()).setDefaultValue(1.75).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedReaperPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedReaperPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedReaperPrime"), ModConfig.KUVA_WEAPON.movementSpeedReaperPrime.get()).setDefaultValue(0.05).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedReaperPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedReaperPrime::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageVitrica"), ModConfig.KUVA_WEAPON.attackDamageVitrica.get()).setDefaultValue(100.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageVitrica.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageVitrica::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedVitrica"), ModConfig.KUVA_WEAPON.attackSpeedVitrica.get()).setDefaultValue(0.65).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedVitrica.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedVitrica::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedVitrica"), ModConfig.KUVA_WEAPON.movementSpeedVitrica.get()).setDefaultValue(-0.2).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedVitrica.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedVitrica::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageGramPrime"), ModConfig.KUVA_WEAPON.attackDamageGramPrime.get()).setDefaultValue(92.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageGramPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageGramPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedGramPrime"), ModConfig.KUVA_WEAPON.attackSpeedGramPrime.get()).setDefaultValue(0.7).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedGramPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedGramPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedGramPrime"), ModConfig.KUVA_WEAPON.movementSpeedGramPrime.get()).setDefaultValue(-0.15).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedGramPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedGramPrime::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageSanctiMagistar"), ModConfig.KUVA_WEAPON.attackDamageSanctiMagistar.get()).setDefaultValue(72.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageSanctiMagistar.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageSanctiMagistar::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedSanctiMagistar"), ModConfig.KUVA_WEAPON.attackSpeedSanctiMagistar.get()).setDefaultValue(0.85).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedSanctiMagistar.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedSanctiMagistar::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedSanctiMagistar"), ModConfig.KUVA_WEAPON.movementSpeedSanctiMagistar.get()).setDefaultValue(-0.075).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedSanctiMagistar.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedSanctiMagistar::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageDestrezaPrime"), ModConfig.KUVA_WEAPON.attackDamageDestrezaPrime.get()).setDefaultValue(48.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageDestrezaPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageDestrezaPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedDestrezaPrime"), ModConfig.KUVA_WEAPON.attackSpeedDestrezaPrime.get()).setDefaultValue(1.4).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedDestrezaPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedDestrezaPrime::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedDestrezaPrime"), ModConfig.KUVA_WEAPON.movementSpeedDestrezaPrime.get()).setDefaultValue(0.125).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedDestrezaPrime.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedDestrezaPrime::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamagePrismaVeritux"), ModConfig.KUVA_WEAPON.attackDamagePrismaVeritux.get()).setDefaultValue(200.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamagePrismaVeritux.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamagePrismaVeritux::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedPrismaVeritux"), ModConfig.KUVA_WEAPON.attackSpeedPrismaVeritux.get()).setDefaultValue(0.45).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedPrismaVeritux.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedPrismaVeritux::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedPrismaVeritux"), ModConfig.KUVA_WEAPON.movementSpeedPrismaVeritux.get()).setDefaultValue(-0.6).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedPrismaVeritux.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedPrismaVeritux::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageMachete"), ModConfig.KUVA_WEAPON.attackDamageMachete.get()).setDefaultValue(64.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageMachete.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageMachete::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedMachete"), ModConfig.KUVA_WEAPON.attackSpeedMachete.get()).setDefaultValue(1.55).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedMachete.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedMachete::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedMachete"), ModConfig.KUVA_WEAPON.movementSpeedMachete.get()).setDefaultValue(0.025).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedMachete.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedMachete::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageKuvaGhoulsaw"), ModConfig.KUVA_WEAPON.attackDamageKuvaGhoulsaw.get()).setDefaultValue(76.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageKuvaGhoulsaw.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageKuvaGhoulsaw::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedKuvaGhoulsaw"), ModConfig.KUVA_WEAPON.attackSpeedKuvaGhoulsaw.get()).setDefaultValue(1.2).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedKuvaGhoulsaw.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedKuvaGhoulsaw::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedKuvaGhoulsaw"), ModConfig.KUVA_WEAPON.movementSpeedKuvaGhoulsaw.get()).setDefaultValue(0.015).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedKuvaGhoulsaw.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedKuvaGhoulsaw::set).build());

        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackDamageCaustacyst"), ModConfig.KUVA_WEAPON.attackDamageCaustacyst.get()).setDefaultValue(56.0).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackDamageCaustacyst.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackDamageCaustacyst::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.attackSpeedCaustacyst"), ModConfig.KUVA_WEAPON.attackSpeedCaustacyst.get()).setDefaultValue(1.3).setMin(0.0).setTooltip(Component.translatable("config.kuvalich.attackSpeedCaustacyst.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.attackSpeedCaustacyst::set).build());
        weaponAttributeCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.movementSpeedCaustacyst"), ModConfig.KUVA_WEAPON.movementSpeedCaustacyst.get()).setDefaultValue(0.125).setMin(-1.0).setMax(1.0).setTooltip(Component.translatable("config.kuvalich.movementSpeedCaustacyst.tooltip")).setSaveConsumer(ModConfig.KUVA_WEAPON.movementSpeedCaustacyst::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 模组管理
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory moduleCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.module"));

        moduleCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.moduleAttributeMultiplier"), ModConfig.KUVA_LICH.moduleAttributeMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.moduleAttributeMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.moduleAttributeMultiplier::set).build());
        moduleCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.keyAttributeMultiplier"), ModConfig.KUVA_LICH.keyAttributeMultiplier.get()).setDefaultValue(1.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.keyAttributeMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.keyAttributeMultiplier::set).build());

        moduleCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.formaLockEnabled"), ModConfig.KUVA_LICH.formaLockEnabled.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.formaLockEnabled.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.formaLockEnabled::set).build());
        moduleCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.formaLockChance"), ModConfig.KUVA_LICH.formaLockChance.get()).setDefaultValue(10.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.formaLockChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.formaLockChance::set).build());

        moduleCategory.addEntry(entryBuilder.startStrList(
                        Component.translatable("config.kuvalich.disabledModuleTypes"),
                        new java.util.ArrayList<>(ModuleConfig.DISABLED_MODULE_TYPES.get()))
                .setDefaultValue(Arrays.asList())
                .setTooltip(Component.translatable("config.kuvalich.disabledModuleTypes.tooltip"))
                .setSaveConsumer(list -> {
                    ModuleConfig.DISABLED_MODULE_TYPES.set(list);
                    ModuleConfig.rebuildCache();
                })
                .build());
        moduleCategory.addEntry(strList(entryBuilder, "attributeValueRanges",
                ModuleConfig.ATTRIBUTE_VALUE_RANGES, ModuleConfig::rebuildCache));
        moduleCategory.addEntry(strList(entryBuilder, "attributeTotalCaps",
                ModuleConfig.ATTRIBUTE_TOTAL_CAPS, ModuleConfig::rebuildCache));

        // ═══════════════════════════════════════════════════════════════
        // 多槽位装备模组系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory multiSlotCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.multiSlot"));

        multiSlotCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableOffhandModule"), ModConfig.KUVA_LICH.enableOffhandModule.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.enableOffhandModule.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableOffhandModule::set).build());
        multiSlotCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableHelmetModule"), ModConfig.KUVA_LICH.enableHelmetModule.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableHelmetModule.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableHelmetModule::set).build());
        multiSlotCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableChestplateModule"), ModConfig.KUVA_LICH.enableChestplateModule.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableChestplateModule.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableChestplateModule::set).build());
        multiSlotCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableLeggingsModule"), ModConfig.KUVA_LICH.enableLeggingsModule.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableLeggingsModule.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableLeggingsModule::set).build());
        multiSlotCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableBootsModule"), ModConfig.KUVA_LICH.enableBootsModule.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableBootsModule.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableBootsModule::set).build());
        multiSlotCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableCuriosModule"), ModConfig.KUVA_LICH.enableCuriosModule.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableCuriosModule.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableCuriosModule::set).build());
        multiSlotCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.curiosModuleMaxSlots"), ModConfig.KUVA_LICH.curiosModuleMaxSlots.get()).setDefaultValue(999).setMin(1).setMax(999).setTooltip(Component.translatable("config.kuvalich.curiosModuleMaxSlots.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.curiosModuleMaxSlots::set).build());
        multiSlotCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.offhandEffectMultiplier"), ModConfig.KUVA_LICH.offhandEffectMultiplier.get()).setDefaultValue(50.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.offhandEffectMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.offhandEffectMultiplier::set).build());
        multiSlotCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.armorEffectMultiplier"), ModConfig.KUVA_LICH.armorEffectMultiplier.get()).setDefaultValue(25.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.armorEffectMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.armorEffectMultiplier::set).build());
        multiSlotCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.curiosEffectMultiplier"), ModConfig.KUVA_LICH.curiosEffectMultiplier.get()).setDefaultValue(25.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.curiosEffectMultiplier.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.curiosEffectMultiplier::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 三合一合成系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory recastCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.recast"));

        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enablePrimeModuleRecast"), ModConfig.KUVA_LICH.enablePrimeModuleRecast.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enablePrimeModuleRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enablePrimeModuleRecast::set).build());
        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableRivenModuleRecast"), ModConfig.KUVA_LICH.enableRivenModuleRecast.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableRivenModuleRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableRivenModuleRecast::set).build());
        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableCrossTierRecast"), ModConfig.KUVA_LICH.enableCrossTierRecast.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.enableCrossTierRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableCrossTierRecast::set).build());
        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableWarframeModuleRecast"), ModConfig.KUVA_LICH.enableWarframeModuleRecast.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.enableWarframeModuleRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableWarframeModuleRecast::set).build());
        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableWarframePrimeModuleRecast"), ModConfig.KUVA_LICH.enableWarframePrimeModuleRecast.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableWarframePrimeModuleRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableWarframePrimeModuleRecast::set).build());
        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableWarframeRivenModuleRecast"), ModConfig.KUVA_LICH.enableWarframeRivenModuleRecast.get()).setDefaultValue(false).setTooltip(Component.translatable("config.kuvalich.enableWarframeRivenModuleRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableWarframeRivenModuleRecast::set).build());
        recastCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableWarframeCrossTierRecast"), ModConfig.KUVA_LICH.enableWarframeCrossTierRecast.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.enableWarframeCrossTierRecast.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableWarframeCrossTierRecast::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 模组等级系统
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory moduleLevelCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.moduleLevel"));

        moduleLevelCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableModuleLevelSystem"), ModConfig.KUVA_LICH.enableModuleLevelSystem.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.enableModuleLevelSystem.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableModuleLevelSystem::set).build());
        moduleLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.moduleMaxLevel"), ModConfig.KUVA_LICH.moduleMaxLevel.get()).setDefaultValue(10).setMin(2).setMax(100).setTooltip(Component.translatable("config.kuvalich.moduleMaxLevel.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.moduleMaxLevel::set).build());
        moduleLevelCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.endoDropChance"), ModConfig.KUVA_LICH.endoDropChance.get()).setDefaultValue(10.0).setMin(0.0).setMax(100.0).setTooltip(Component.translatable("config.kuvalich.endoDropChance.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.endoDropChance::set).build());
        // 新增：内融核心掉落数量范围
        moduleLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.endoDropMinAmount"), ModConfig.KUVA_LICH.endoDropMinAmount.get()).setDefaultValue(1).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.endoDropMinAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.endoDropMinAmount::set).build());
        moduleLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.endoDropMaxAmount"), ModConfig.KUVA_LICH.endoDropMaxAmount.get()).setDefaultValue(5).setMin(1).setMax(64).setTooltip(Component.translatable("config.kuvalich.endoDropMaxAmount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.endoDropMaxAmount::set).build());
        moduleLevelCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.endoLastLevelCost"), ModConfig.KUVA_LICH.endoLastLevelCost.get()).setDefaultValue(64).setMin(1).setMax(1024).setTooltip(Component.translatable("config.kuvalich.endoLastLevelCost.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.endoLastLevelCost::set).build());
        moduleLevelCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.endoCostExponent"), ModConfig.KUVA_LICH.endoCostExponent.get()).setDefaultValue(2.0).setMin(1.0).setMax(5.0).setTooltip(Component.translatable("config.kuvalich.endoCostExponent.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.endoCostExponent::set).build());
        // 补全遗漏：精通赋予开关
        moduleLevelCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.enableMasteryOnReveal"), ModConfig.KUVA_LICH.enableMasteryOnReveal.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.enableMasteryOnReveal.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.enableMasteryOnReveal::set).build());

        // ═══════════════════════════════════════════════════════════════
        // TACZ枪械永久强化
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory taczEnhanceCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.taczEnhance"));

        taczEnhanceCategory.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich.taczGunEnhanceEnable"), ModConfig.KUVA_LICH.taczGunEnhanceEnable.get()).setDefaultValue(true).setTooltip(Component.translatable("config.kuvalich.taczGunEnhanceEnable.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.taczGunEnhanceEnable::set).build());
        taczEnhanceCategory.addEntry(entryBuilder.startDoubleField(Component.translatable("config.kuvalich.taczGunEnhancePercent"), ModConfig.KUVA_LICH.taczGunEnhancePercent.get()).setDefaultValue(0.1).setMin(0.01).setMax(10000.0).setTooltip(Component.translatable("config.kuvalich.taczGunEnhancePercent.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.taczGunEnhancePercent::set).build());
        taczEnhanceCategory.addEntry(entryBuilder.startIntField(Component.translatable("config.kuvalich.taczGunEnhanceMaxCount"), ModConfig.KUVA_LICH.taczGunEnhanceMaxCount.get()).setDefaultValue(-1).setMin(-1).setMax(10000).setTooltip(Component.translatable("config.kuvalich.taczGunEnhanceMaxCount.tooltip")).setSaveConsumer(ModConfig.KUVA_LICH.taczGunEnhanceMaxCount::set).build());

        // ═══════════════════════════════════════════════════════════════
        // 第三方魔法识别
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory magicRecognitionCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.magicRecognition"));

        magicRecognitionCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.enableThirdPartyMagicRecognition"),
                        ModConfig.KUVA_LICH.enableThirdPartyMagicRecognition.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.kuvalich.enableThirdPartyMagicRecognition.tooltip"))
                .setSaveConsumer(value -> {
                    ModConfig.KUVA_LICH.enableThirdPartyMagicRecognition.set(value);
                    MagicDamageClassifier.invalidateCache();
                })
                .build());

        magicRecognitionCategory.addEntry(entryBuilder.startStrList(
                        Component.translatable("config.kuvalich.magicDamageNamespaces"),
                        new java.util.ArrayList<>(ModConfig.KUVA_LICH.magicDamageNamespaces.get()))
                .setDefaultValue(ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_NAMESPACES)
                .setTooltip(Component.translatable("config.kuvalich.magicDamageNamespaces.tooltip"))
                .setSaveConsumer(list -> {
                    ModConfig.KUVA_LICH.magicDamageNamespaces.set(list);
                    MagicDamageClassifier.invalidateCache();
                })
                .build());

        magicRecognitionCategory.addEntry(entryBuilder.startStrList(
                        Component.translatable("config.kuvalich.magicDamageTypeWhitelist"),
                        new java.util.ArrayList<>(ModConfig.KUVA_LICH.magicDamageTypeWhitelist.get()))
                .setDefaultValue(ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_TYPE_WHITELIST)
                .setTooltip(Component.translatable("config.kuvalich.magicDamageTypeWhitelist.tooltip"))
                .setSaveConsumer(list -> {
                    ModConfig.KUVA_LICH.magicDamageTypeWhitelist.set(list);
                    MagicDamageClassifier.invalidateCache();
                })
                .build());

        magicRecognitionCategory.addEntry(entryBuilder.startStrList(
                        Component.translatable("config.kuvalich.magicDamageTypeBlacklist"),
                        new java.util.ArrayList<>(ModConfig.KUVA_LICH.magicDamageTypeBlacklist.get()))
                .setDefaultValue(ModConfig.KuvaLichConfig.DEFAULT_MAGIC_DAMAGE_TYPE_BLACKLIST)
                .setTooltip(Component.translatable("config.kuvalich.magicDamageTypeBlacklist.tooltip"))
                .setSaveConsumer(list -> {
                    ModConfig.KUVA_LICH.magicDamageTypeBlacklist.set(list);
                    MagicDamageClassifier.invalidateCache();
                })
                .build());

        // ═══════════════════════════════════════════════════════════════
        // 冒险指南
        // ═══════════════════════════════════════════════════════════════
        ConfigCategory guidebookCategory = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.guidebook"));

        guidebookCategory.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.enableGuidebook"),
                        ModConfig.KUVA_LICH.enableGuidebook.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.kuvalich.enableGuidebook.tooltip"))
                .setSaveConsumer(ModConfig.KUVA_LICH.enableGuidebook::set)
                .build());
        guidebookCategory.addEntry(intIn(entryBuilder, "guide.gui_scale", GuideDisplayConfig.guiScale,
                GuideDisplayConfig.AUTO, GuideDisplayConfig.FOLLOW_GAME, GuideDisplayConfig.MAX_FIXED));
        guidebookCategory.addEntry(bool(entryBuilder, "guide.intro_animation", GuideDisplayConfig.introAnimation, true));
        guidebookCategory.addEntry(bool(entryBuilder, "guide.comm_typewriter", GuideDisplayConfig.commTypewriter, true));
        guidebookCategory.addEntry(bool(entryBuilder, "guide.comm_sound", GuideDisplayConfig.commSound, true));
        guidebookCategory.addEntry(bool(entryBuilder, "guide.guide_sounds", GuideDisplayConfig.guideSounds, true));

        // ═══════════════════════════════════════════════════════════════
        // 面板显示（纯客户端，见 TooltipConfig）
        // ═══════════════════════════════════════════════════════════════
        buildPanelCategory(builder, entryBuilder);
        buildHoverCardCategory(builder, entryBuilder);
        buildEffectsCategory(builder, entryBuilder);

        return builder.build();
    }

    /**
     * 面板显示分类
     *
     * <p>这些配置项来自独立的 {@link TooltipConfig#CLIENT_CONFIG}（{@code Type.CLIENT}），
     * 与 {@code ModConfig.COMMON_CONFIG} 分开存盘，所以这里要单独 save 一次
     * —— {@code createConfigScreen} 顶上的 {@code setSavingRunnable} 只保存了另外两份。</p>
     */
    private static void buildPanelCategory(ConfigBuilder builder, ConfigEntryBuilder entryBuilder) {
        ConfigCategory panel = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.panel"));

        TooltipConfig.PanelConfig cfg = TooltipConfig.PANEL;

        panel.addEntry(toggle(entryBuilder, "enabled", cfg.enabled, true));

        panel.addEntry(entryBuilder.startEnumSelector(
                        Component.translatable("config.kuvalich.panel.position"),
                        TooltipConfig.Position.class, cfg.position.get())
                .setDefaultValue(TooltipConfig.Position.AUTO)
                .setTooltip(Component.translatable("config.kuvalich.panel.position.tooltip"))
                .setSaveConsumer(cfg.position::set)
                .build());

        panel.addEntry(entryBuilder.startEnumSelector(
                        Component.translatable("config.kuvalich.panel.density"),
                        TooltipConfig.Density.class, cfg.density.get())
                .setDefaultValue(TooltipConfig.Density.COMPACT)
                .setTooltip(Component.translatable("config.kuvalich.panel.density.tooltip"))
                .setSaveConsumer(cfg.density::set)
                .build());

        panel.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.panel.maxLines"), cfg.maxLines.get())
                .setDefaultValue(24).setMin(8).setMax(80)
                .setTooltip(Component.translatable("config.kuvalich.panel.maxLines.tooltip"))
                .setSaveConsumer(cfg.maxLines::set)
                .build());

        panel.addEntry(entryBuilder.startDoubleField(
                        Component.translatable("config.kuvalich.panel.widthRatio"), cfg.widthRatio.get())
                .setDefaultValue(0.5).setMin(0.3).setMax(0.9)
                .setTooltip(Component.translatable("config.kuvalich.panel.widthRatio.tooltip"))
                .setSaveConsumer(cfg.widthRatio::set)
                .build());

        panel.addEntry(entryBuilder.startIntField(
                        Component.translatable("config.kuvalich.panel.rowHeight"), cfg.rowHeight.get())
                .setDefaultValue(10).setMin(7).setMax(14)
                .setTooltip(Component.translatable("config.kuvalich.panel.rowHeight.tooltip"))
                .setSaveConsumer(cfg.rowHeight::set)
                .build());

        panel.addEntry(toggle(entryBuilder, "showGutter", cfg.showGutter, false));

        panel.addEntry(entryBuilder.startEnumSelector(
                        Component.translatable("config.kuvalich.panel.symbolStyle"),
                        TooltipConfig.SymbolStyle.class, cfg.symbolStyle.get())
                .setDefaultValue(TooltipConfig.SymbolStyle.UNICODE)
                .setTooltip(Component.translatable("config.kuvalich.panel.symbolStyle.tooltip"))
                .setSaveConsumer(cfg.symbolStyle::set)
                .build());

        panel.addEntry(toggle(entryBuilder, "hideIrrelevantGroups", cfg.hideIrrelevantGroups, true));
        panel.addEntry(toggle(entryBuilder, "showDamageGroup", cfg.showDamageGroup, true));
        panel.addEntry(toggle(entryBuilder, "showGunGroup", cfg.showGunGroup, true));
        panel.addEntry(toggle(entryBuilder, "showRareGroup", cfg.showRareGroup, true));
        panel.addEntry(toggle(entryBuilder, "showUnknownAttributes", cfg.showUnknownAttributes, true));
        panel.addEntry(toggle(entryBuilder, "showStacks", cfg.showStacks, true));

        panel.addEntry(entryBuilder.startEnumSelector(
                        Component.translatable("config.kuvalich.panel.stackStyle"),
                        TooltipConfig.StackStyle.class, cfg.stackStyle.get())
                .setDefaultValue(TooltipConfig.StackStyle.DOTS)
                .setTooltip(Component.translatable("config.kuvalich.panel.stackStyle.tooltip"))
                .setSaveConsumer(cfg.stackStyle::set)
                .build());

        panel.addEntry(toggle(entryBuilder, "showDecayTimer", cfg.showDecayTimer, true));
        panel.addEntry(toggle(entryBuilder, "showGroupBands", cfg.showGroupBands, true));
        panel.addEntry(toggle(entryBuilder, "showElements", cfg.showElements, true));
        panel.addEntry(toggle(entryBuilder, "showExtraSlots", cfg.showExtraSlots, true));
        panel.addEntry(toggle(entryBuilder, "showModuleList", cfg.showModuleList, true));
        panel.addEntry(toggle(entryBuilder, "showClampWarning", cfg.showClampWarning, true));
    }

    private static void buildHoverCardCategory(ConfigBuilder builder, ConfigEntryBuilder entryBuilder) {
        ConfigCategory card = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.hover_card"));

        card.addEntry(bool(entryBuilder, "hover_card.enabled", HoverCardConfig.enabled, true));
        card.addEntry(intIn(entryBuilder, "hover_card.unfoldSizePercent", HoverCardConfig.sizePercent, 45, 33, 100));
        card.addEntry(bool(entryBuilder, "hover_card.tilt", HoverCardConfig.tilt, true));
    }

    private static void buildEffectsCategory(ConfigBuilder builder, ConfigEntryBuilder entryBuilder) {
        ConfigCategory fx = builder.getOrCreateCategory(
                Component.translatable("config.kuvalich.category.effects"));

        fx.addEntry(enumOf(entryBuilder, "effects.intensity", EffectsDisplayConfig.Intensity.class,
                EffectsDisplayConfig.intensity, EffectsDisplayConfig.Intensity.FULL));
        fx.addEntry(bool(entryBuilder, "effects.additive_glow", EffectsDisplayConfig.additiveGlow, true));
        fx.addEntry(bool(entryBuilder, "effects.screen_effects", EffectsDisplayConfig.screenEffects, true));
        fx.addEntry(bool(entryBuilder, "effects.screen_flash", EffectsDisplayConfig.screenFlash, true));
        fx.addEntry(dblIn(entryBuilder, "effects.ui_volume", EffectsDisplayConfig.uiVolume, 1.0, 0.0, 1.0));
        fx.addEntry(bool(entryBuilder, "effects.lich_alert", EffectsDisplayConfig.lichAlert, true));
        fx.addEntry(bool(entryBuilder, "effects.damage_number_pop", EffectsDisplayConfig.damageNumberPop, true));
        fx.addEntry(bool(entryBuilder, "effects.comm_hud", EffectsDisplayConfig.commHud, true));
        fx.addEntry(bool(entryBuilder, "effects.comm_chat_copy", EffectsDisplayConfig.commChatCopy, false));
        fx.addEntry(dblIn(entryBuilder, "effects.comm_ghost", EffectsDisplayConfig.commGhost, 0.5, 0.0, 1.0));
        fx.addEntry(bool(entryBuilder, "effects.comm_static", EffectsDisplayConfig.commStatic, true));
        fx.addEntry(bool(entryBuilder, "effects.combat_sound_plus", EffectsDisplayConfig.combatSoundPlus, false));
        fx.addEntry(bool(entryBuilder, "effects.thrall_alert", EffectsDisplayConfig.thrallAlert, false));
        fx.addEntry(bool(entryBuilder, "effects.thrall_outline", EffectsDisplayConfig.thrallOutline, true));
        fx.addEntry(bool(entryBuilder, "effects.thrall_marker", EffectsDisplayConfig.thrallMarker, false));
        fx.addEntry(bool(entryBuilder, "effects.lich_edge_pulse", EffectsDisplayConfig.lichEdgePulse, false));
        fx.addEntry(bool(entryBuilder, "effects.lich_mutter", EffectsDisplayConfig.lichMutter, true));
        fx.addEntry(bool(entryBuilder, "effects.lich_nameplates", EffectsDisplayConfig.lichNameplates, true));
        fx.addEntry(bool(entryBuilder, "effects.archive_intro", EffectsDisplayConfig.archiveIntro, true));
        fx.addEntry(bool(entryBuilder, "effects.mercy_camera", EffectsDisplayConfig.mercyCamera, true));
        fx.addEntry(enumOf(entryBuilder, "effects.mercy_camera_motion", pers.roinflam.kuvalich.mercy.MercyCameraPath.Motion.class,
                EffectsDisplayConfig.mercyCameraMotion, pers.roinflam.kuvalich.mercy.MercyCameraPath.Motion.FULL));
        fx.addEntry(bool(entryBuilder, "effects.thrall_third_person", EffectsDisplayConfig.thrallThirdPerson, false));
        fx.addEntry(bool(entryBuilder, "effects.thrall_push_in", EffectsDisplayConfig.thrallPushIn, false));
        fx.addEntry(bool(entryBuilder, "effects.mercy_short_outro", EffectsDisplayConfig.mercyShortOutro, false));
        fx.addEntry(bool(entryBuilder, "effects.mercy_hitstop", EffectsDisplayConfig.mercyHitstop, true));
        fx.addEntry(dblIn(entryBuilder, "effects.mercy_shake", EffectsDisplayConfig.mercyShake, 1.0, 0.0, 2.0));
        fx.addEntry(bool(entryBuilder, "effects.mercy_vanilla_model", EffectsDisplayConfig.mercyVanillaModel, true));
        fx.addEntry(bool(entryBuilder, "effects.mercy_rankup_sound", EffectsDisplayConfig.mercyRankupSound, true));
        fx.addEntry(bool(entryBuilder, "effects.kuva_state_fx", EffectsDisplayConfig.kuvaStateFx, true));
        fx.addEntry(bool(entryBuilder, "effects.hud_notices", EffectsDisplayConfig.hudNotices, true));
        fx.addEntry(enumOf(entryBuilder, "effects.ephemera", EffectsDisplayConfig.EphemeraMode.class,
                EffectsDisplayConfig.ephemera, EffectsDisplayConfig.EphemeraMode.ALL));
        fx.addEntry(intIn(entryBuilder, "effects.ephemera_max_visible", EffectsDisplayConfig.ephemeraMaxVisible, 12, 1, 64));
        fx.addEntry(intIn(entryBuilder, "effects.ephemera_distance", EffectsDisplayConfig.ephemeraDistance, 32, 16, 64));
    }

    private static <E extends Enum<E>> me.shedaniel.clothconfig2.api.AbstractConfigListEntry<E> enumOf(
            ConfigEntryBuilder entryBuilder, String name, Class<E> type,
            net.minecraftforge.common.ForgeConfigSpec.EnumValue<E> value, E defaultValue) {
        return entryBuilder.startEnumSelector(Component.translatable("config.kuvalich." + name), type, value.get())
                .setDefaultValue(defaultValue)
                .setTooltip(Component.translatable("config.kuvalich." + name + ".tooltip"))
                .setSaveConsumer(value::set)
                .build();
    }

    /** 字符串列表，默认为空；afterSave 给要重建缓存的项用 */
    private static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<java.util.List<String>> strList(
            ConfigEntryBuilder entryBuilder, String name,
            net.minecraftforge.common.ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> value,
            Runnable afterSave) {
        return entryBuilder.startStrList(Component.translatable("config.kuvalich." + name),
                        new java.util.ArrayList<String>(value.get()))
                .setDefaultValue(java.util.List.of())
                .setTooltip(Component.translatable("config.kuvalich." + name + ".tooltip"))
                .setSaveConsumer(list -> {
                    value.set(list);
                    if (afterSave != null) {
                        afterSave.run();
                    }
                })
                .build();
    }

    /** 服务端配置的布尔开关：名字和提示取 {@code config.kuvalich.<name>} / {@code .tooltip} */
    private static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<Boolean> bool(
            ConfigEntryBuilder entryBuilder, String name,
            net.minecraftforge.common.ForgeConfigSpec.BooleanValue value, boolean defaultValue) {
        return entryBuilder.startBooleanToggle(Component.translatable("config.kuvalich." + name), value.get())
                .setDefaultValue(defaultValue)
                .setTooltip(Component.translatable("config.kuvalich." + name + ".tooltip"))
                .setSaveConsumer(value::set)
                .build();
    }

    /** 维度列表（默认只有主世界） */
    private static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<java.util.List<String>> dimensions(
            ConfigEntryBuilder entryBuilder, String name,
            net.minecraftforge.common.ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> value) {
        return entryBuilder.startStrList(Component.translatable("config.kuvalich." + name),
                        new java.util.ArrayList<String>(value.get()))
                .setDefaultValue(java.util.List.of("minecraft:overworld"))
                .setTooltip(Component.translatable("config.kuvalich." + name + ".tooltip"))
                .setSaveConsumer(value::set)
                .build();
    }

    /** 服务端配置的整数项，范围和配置文件里的一致 */
    private static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<Integer> intIn(
            ConfigEntryBuilder entryBuilder, String name,
            net.minecraftforge.common.ForgeConfigSpec.IntValue value, int defaultValue, int min, int max) {
        return entryBuilder.startIntField(Component.translatable("config.kuvalich." + name), value.get())
                .setDefaultValue(defaultValue)
                .setMin(min)
                .setMax(max)
                .setTooltip(Component.translatable("config.kuvalich." + name + ".tooltip"))
                .setSaveConsumer(value::set)
                .build();
    }

    /** 服务端配置的小数项，范围和配置文件里的一致 */
    private static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<Double> dblIn(
            ConfigEntryBuilder entryBuilder, String name,
            net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, double defaultValue, double min, double max) {
        return entryBuilder.startDoubleField(Component.translatable("config.kuvalich." + name), value.get())
                .setDefaultValue(defaultValue)
                .setMin(min)
                .setMax(max)
                .setTooltip(Component.translatable("config.kuvalich." + name + ".tooltip"))
                .setSaveConsumer(value::set)
                .build();
    }

    /** 布尔开关的样板收敛：一条配置项从 6 行降到 1 行 */
    private static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<Boolean> toggle(
            ConfigEntryBuilder entryBuilder, String name,
            net.minecraftforge.common.ForgeConfigSpec.BooleanValue value, boolean defaultValue) {
        return entryBuilder.startBooleanToggle(
                        Component.translatable("config.kuvalich.panel." + name), value.get())
                .setDefaultValue(defaultValue)
                .setTooltip(Component.translatable("config.kuvalich.panel." + name + ".tooltip"))
                .setSaveConsumer(value::set)
                .build();
    }
}
