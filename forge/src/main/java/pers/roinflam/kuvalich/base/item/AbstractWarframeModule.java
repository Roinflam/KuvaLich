package pers.roinflam.kuvalich.base.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.module.level.ModuleLevelTooltipHelper;

import javax.annotation.Nonnull;
import java.util.*;

/**
 * 战甲模组基类（1.20.1版本）
 * Warframe Module Base Class
 *
 * 属性词条根据等级动态缩放显示
 * 满级不显示等级Tooltip
 * 裂罅在安魂之融中显示洗卡费用（倾向+次数双维度）
 * 升级费用根据品质缩放（铜25%/银50%/金75%/Prime&裂罅100%）
 *
 * <p>显示取整修正：百分比与固定值显示由向零截断改为 {@code Math.round}。
 * float 无法精确表示 0.9 / 0.7 / 0.35 这类十进制小数
 * （0.9f 的真实值是 0.89999997615814209），乘 100 后截断会掉一位，
 * 把 90% 显示成 89%。模组定义里的 {@code 0.90001F} 尾数即为绕开此问题的补丁，
 * 根因修掉后可以清理。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public abstract class AbstractWarframeModule extends AbstractModule {

    public static final Set<String> WARFRAME_ATTRIBUTE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "health", "shield", "armor", "sprintSpeed", "shieldRecoveryRate",
                    "shieldRecoveryDelay", "knockbackResistance", "fireProtection",
                    "electricProtection", "homologousProtection", "reachDistance",
                    "diggingSpeed", "responseRate", "itemDropMultiplier", "oreDropMultiplier",
                    "jumpBoost", "fallProtection",
                    "fixedHealth", "fixedShield", "fixedArmor",
                    "killStackHealth", "killStackShield", "killStackArmor", "killStackSprintSpeed",
                    "killStackShieldRecoveryRate", "killStackShieldRecoveryDelay",
                    "killStackFireProtection", "killStackElectricProtection",
                    "killStackHomologousProtection", "killStackResponseRate",
                    "killStackItemDropMultiplier", "killStackDiggingSpeed"
            ))
    );

    public AbstractWarframeModule(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public boolean isWarframe() {
        return true;
    }

    @net.minecraftforge.api.distmarker.OnlyIn(Dist.CLIENT)
    @SubscribeEvent(order = 10)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        if (itemStack == null || itemStack.isEmpty()) { return; }
        Item item = itemStack.getItem();
        if (!(item instanceof AbstractWarframeModule)) { return; }
        List<Component> tooltip = event.getToolTip();
        if (AbstractModule.isRandom(itemStack)) {
            // 固定在名称后插入三行 "+??% ???"，不再依赖 tooltip 当前行数（同 AbstractItemModule）
            for (int i = 1; i <= 3; i++) {
                tooltip.add(Math.min(i, tooltip.size()), Component.translatable("kuvaweapon.warframe_type_random.tooltip")
                        .withStyle(KuvaPalette.style(KuvaPalette.MUTED)));
            }
        } else {
            addAttributeTooltips(tooltip, itemStack, item, event.getEntity());
        }
    }

    // @OnlyIn：本方法引用了 @OnlyIn(Dist.CLIENT) 的 LiveStackView。
    //    HotSpot 对 invokestatic 是惰性解析的，不标也不会在专用服务端炸；
    //    但标上之后 RuntimeDistCleaner 会直接把整段字节码剔掉，是零成本的保险，
    //    也与旧 WeaponModuleHandler 的做法一致。
    @net.minecraftforge.api.distmarker.OnlyIn(Dist.CLIENT)
    private static void addAttributeTooltips(List<Component> tooltip, ItemStack itemStack, Item item,
                                             net.minecraft.world.entity.player.Player viewer) {
        int number = 1;

        if (item instanceof WarframeRivenModule) {
            number = addRivenTooltips(tooltip, itemStack, number);
        }

        // 等级系统Tooltip（满级自动跳过）
        if (ModuleLevelHelper.isLevelSystemEnabled()) {
            int currentLevel = ModuleLevelHelper.getModuleLevel(itemStack);
            int maxLevel = ModuleLevelHelper.getMaxLevel();
            number += ModuleLevelTooltipHelper.appendLevelTooltip(tooltip, number, currentLevel, maxLevel);
            // 传入itemStack以支持品质缩放费用显示
            number += ModuleLevelTooltipHelper.appendUpgradeCostTooltipIfInEvolve(tooltip, number, currentLevel, itemStack);
        }

        // 属性值根据等级缩放后显示
        double levelMult = ModuleLevelHelper.getEffectiveMultiplier(itemStack);

        for (Map.Entry<String, Double> attributeTag : AbstractModule.getAttributes(itemStack)) {
            String attributeKey = attributeTag.getKey();
            double scaledValue = attributeTag.getValue() * levelMult;

            if (attributeKey.equals("fixedHealth") || attributeKey.equals("fixedShield") || attributeKey.equals("fixedArmor")) {
                Component attributeName = Component.translatable("kuvaweapon.warframe_attribute_type." + attributeKey);
                int color = getModuleColor(item);
                // 用 Math.round 代替截断：固定值同样可能因 float 精度掉 1
                tooltip.add(number++, Component.literal("+" + (int) Math.round(scaledValue) + " ")
                        .append(attributeName).withStyle(KuvaPalette.style(color)));
            } else {
                String prefix = scaledValue >= 0 ? "+" : "";
                // 用 Math.round 代替截断：避免 0.9 因 float 精度显示成 89%
                int percentage = (int) Math.round(scaledValue * 100);
                Component attributeName;
                if (attributeKey.startsWith("killStack")) {
                    int maxStacks = getMaxStacksForAttribute(attributeKey);
                    attributeName = Component.translatable("kuvaweapon.warframe_attribute_type." + attributeKey, maxStacks);
                } else {
                    attributeName = Component.translatable("kuvaweapon.warframe_attribute_type." + attributeKey);
                }
                int color = getModuleColor(item);
                net.minecraft.network.chat.MutableComponent line = Component.literal(prefix + percentage + "% ")
                        .append(attributeName).withStyle(KuvaPalette.style(color));

                // 叠层词条追加玩家当前层数。
                //    战甲类叠层的客户端镜像在 WarframeModuleHandler 里，与武器类不是同一张表；
                //    LiveStackView 已统一两条读取路径，这里不要直接调 KillStackManager。
                Component live = pers.roinflam.kuvalich.client.tooltip.LiveStackView.liveStackSuffix(attributeKey, viewer);
                if (live != null) {
                    line.append(live);
                }
                tooltip.add(number++, line);
            }
        }

        tooltip.add(number, Component.translatable("kuvaweapon.warframe_type.tooltip")
                .withStyle(KuvaPalette.style(KuvaPalette.VALUE)));
    }

    public static int getMaxStacksForAttribute(String attributeKey) {
        switch (attributeKey) {
            case "killStackHealth": return ModConfig.KUVA_LICH.maxStacksHealth.get();
            case "killStackShield": return ModConfig.KUVA_LICH.maxStacksShield.get();
            case "killStackArmor": return ModConfig.KUVA_LICH.maxStacksArmor.get();
            case "killStackSprintSpeed": return ModConfig.KUVA_LICH.maxStacksSprintSpeed.get();
            case "killStackShieldRecoveryRate": return ModConfig.KUVA_LICH.maxStacksShieldRecoveryRate.get();
            case "killStackShieldRecoveryDelay": return ModConfig.KUVA_LICH.maxStacksShieldRecoveryDelay.get();
            case "killStackFireProtection": return ModConfig.KUVA_LICH.maxStacksFireProtection.get();
            case "killStackElectricProtection": return ModConfig.KUVA_LICH.maxStacksElectricProtection.get();
            case "killStackHomologousProtection": return ModConfig.KUVA_LICH.maxStacksHomologousProtection.get();
            case "killStackResponseRate": return ModConfig.KUVA_LICH.maxStacksResponseRate.get();
            case "killStackItemDropMultiplier": return ModConfig.KUVA_LICH.maxStacksItemDropMultiplier.get();
            case "killStackDiggingSpeed": return ModConfig.KUVA_LICH.maxStacksDiggingSpeed.get();
            default: return 0;
        }
    }

    private static int addRivenTooltips(List<Component> tooltip, ItemStack itemStack, int startIndex) {
        int trend = WarframeRivenModule.getTrend(itemStack);
        StringBuilder trendBar = new StringBuilder(5);
        for (int i = 0; i < trend; i++) { trendBar.append("●"); }
        for (int i = trend; i < 5; i++) { trendBar.append("○"); }
        tooltip.add(startIndex++,
                Component.translatable("kuvaweapon.warframe_type_riven_trend.tooltip")
                        // 子组件只带 BOLD、自身不设颜色，颜色靠组件树从外层继承——不要给它塞一个不含颜色的新 Style
                        .append(" ").append(Component.literal(trendBar.toString()).withStyle(ChatFormatting.BOLD))
                        .withStyle(KuvaPalette.style(KuvaPalette.rarity(4))));
        int cycle = WarframeRivenModule.getCycle(itemStack);
        if (cycle > 0) {
            tooltip.add(startIndex++,
                    Component.translatable("kuvaweapon.warframe_type_riven_cycle.tooltip")
                            .append(" ").append(Component.literal(String.valueOf(cycle)).withStyle(ChatFormatting.BOLD))
                            .withStyle(KuvaPalette.style(KuvaPalette.rarity(4))));
        }
        // 在安魂之融中显示洗卡所需赤毒（战甲裂罅公式：min(cycle,8) + trend²）
        startIndex += ModuleLevelTooltipHelper.appendRivenCycleCostTooltipIfInEvolve(
                tooltip, startIndex, trend, cycle, true);
        return startIndex;
    }

    /**
     * 模组品质档位色
     *
     * <p><b>这里改掉了一处与模组自身命名自相矛盾的配色。</b>
     * 改造前是 Common=GOLD / Uncommon=AQUA / Rare=YELLOW / Prime=WHITE，
     * 而模组在 lang 与图鉴里的叫法是「青铜 / 白银 / 黄金 / Prime」——
     * 青铜被涂成金色、黄金被涂成黄色，两者几乎同色，玩家分不出手上是铜卡还是金卡。
     * 现在统一走 {@link KuvaPalette#rarity(int)}，与图鉴指示器（唯一对得上命名的那套）一致。</p>
     *
     * @param item 模组物品
     * @return RGB（不再是 ChatFormatting）
     */
    private static int getModuleColor(Item item) {
        if (item instanceof WarframeCommonModule) return KuvaPalette.rarity(0);     // 青铜
        if (item instanceof WarframeUncommonModule) return KuvaPalette.rarity(1);   // 白银
        if (item instanceof WarframeRareModule) return KuvaPalette.rarity(2);       // 黄金
        if (item instanceof WarframePrimeModule) return KuvaPalette.rarity(3);      // Prime
        if (item instanceof WarframeRivenModule) return KuvaPalette.rarity(4);      // 裂罅
        // 防御性兜底：上面五个子类已穷尽全树所有 extends 本类的具体类型，实际走不到。
        return KuvaPalette.VALUE;
    }
}
