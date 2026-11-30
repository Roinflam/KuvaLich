package pers.roinflam.kuvalich.client.tooltip.item;

import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.MutableComponent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.base.item.AbstractWarframeModule;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.client.tooltip.LiveStackView;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.client.tooltip.ModuleLevelTooltipHelper;
import pers.roinflam.kuvalich.utils.KuvaPalette;

import java.util.List;
import java.util.Map;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class WarframeModuleTooltip {

    private WarframeModuleTooltip() {
    }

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

    private static void addAttributeTooltips(List<Component> tooltip, ItemStack itemStack, Item item,
                                             EntityPlayer viewer) {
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
                    int maxStacks = AbstractWarframeModule.getMaxStacksForAttribute(attributeKey);
                    attributeName = Component.translatable("kuvaweapon.warframe_attribute_type." + attributeKey, maxStacks);
                } else {
                    attributeName = Component.translatable("kuvaweapon.warframe_attribute_type." + attributeKey);
                }
                int color = getModuleColor(item);
                MutableComponent line = Component.literal(prefix + percentage + "% ")
                        .append(attributeName).withStyle(KuvaPalette.style(color));

                // 叠层词条追加玩家当前层数。
                //    战甲类叠层的客户端镜像在 WarframeModuleHandler 里，与武器类不是同一张表；
                //    LiveStackView 已统一两条读取路径，这里不要直接调 KillStackManager。
                Component live = LiveStackView.liveStackSuffix(attributeKey, viewer);
                if (live != null) {
                    line.append(live);
                }
                tooltip.add(number++, line);
            }
        }

        tooltip.add(number, Component.translatable("kuvaweapon.warframe_type.tooltip")
                .withStyle(KuvaPalette.style(KuvaPalette.VALUE)));
    }

    private static int addRivenTooltips(List<Component> tooltip, ItemStack itemStack, int startIndex) {
        int trend = WarframeRivenModule.getTrend(itemStack);
        StringBuilder trendBar = new StringBuilder(5);
        for (int i = 0; i < trend; i++) { trendBar.append("●"); }
        for (int i = trend; i < 5; i++) { trendBar.append("○"); }
        tooltip.add(startIndex++,
                Component.translatable("kuvaweapon.warframe_type_riven_trend.tooltip")
                        // 子组件只带 BOLD、自身不设颜色，颜色靠组件树从外层继承——不要给它塞一个不含颜色的新 Style
                        .append(" ").append(Component.literal(trendBar.toString()).withStyle(TextFormatting.BOLD))
                        .withStyle(KuvaPalette.style(KuvaPalette.rarity(4))));
        int cycle = WarframeRivenModule.getCycle(itemStack);
        if (cycle > 0) {
            tooltip.add(startIndex++,
                    Component.translatable("kuvaweapon.warframe_type_riven_cycle.tooltip")
                            .append(" ").append(Component.literal(String.valueOf(cycle)).withStyle(TextFormatting.BOLD))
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
