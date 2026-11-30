package pers.roinflam.kuvalich.client.tooltip.item;

import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.MutableComponent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.base.item.AbstractWeaponModule;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.client.tooltip.LiveStackView;
import pers.roinflam.kuvalich.item.module.weapon.*;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.client.tooltip.ModuleLevelTooltipHelper;
import pers.roinflam.kuvalich.utils.KuvaPalette;

import java.util.List;
import java.util.Map;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class WeaponModuleTooltip {

    private WeaponModuleTooltip() {
    }

    @SubscribeEvent(order = 9)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        if (itemStack == null || itemStack.isEmpty()) { return; }
        Item item = itemStack.getItem();
        if (!(item instanceof AbstractWeaponModule)) { return; }
        List<Component> tooltip = event.getToolTip();
        if (AbstractModule.isRandom(itemStack)) {
            // 固定在名称后插入三行 "+??% ???"（模仿三条被遮住的词条）。
            //    原来的 i < tooltip.size() 条件让行数取决于 tooltip 当前有几行：
            //    普通模式下只有名称一行时一行都不显示，开了 F3+H 又会显示三行
            for (int i = 1; i <= 3; i++) {
                tooltip.add(Math.min(i, tooltip.size()), Component.translatable("kuvaweapon.item_type_random.tooltip")
                        .withStyle(KuvaPalette.style(KuvaPalette.MUTED)));
            }
        } else {
            addAttributeTooltips(tooltip, itemStack, item, event.getEntity());
        }
    }

    private static void addAttributeTooltips(List<Component> tooltip, ItemStack itemStack, Item item,
                                             EntityPlayer viewer) {
        int number = 1;

        if (item instanceof WeaponRivenModule) {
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
            double scaledValue = attributeTag.getValue() * levelMult;
            String prefix = scaledValue >= 0 ? "+" : "";
            String attributeKey = attributeTag.getKey();
            // 秒杀概率数值极小（如0.01%），保留小数避免取整后显示为0%，并去掉末尾多余的0（0.010%→0.01%）；其余词条整数显示
            String valueText;
            if (attributeKey.equals("execute_chance")) {
                String percentText = String.format("%.3f", scaledValue * 100);
                if (percentText.indexOf('.') >= 0) {
                    percentText = percentText.replaceAll("0+$", "").replaceAll("\\.$", "");
                }
                valueText = percentText + "%";
            } else {
                // 用 Math.round 代替截断：避免 0.9 因 float 精度显示成 89%
                valueText = (int) Math.round(scaledValue * 100) + "%";
            }

            Component attributeName;
            if (attributeKey.startsWith("killStack")) {
                int maxStacks = AbstractWeaponModule.getMaxStacksForAttribute(attributeKey);
                attributeName = Component.translatable("kuvaweapon.item_attribute_type." + attributeKey, maxStacks);
            } else {
                attributeName = Component.translatable("kuvaweapon.item_attribute_type." + attributeKey);
            }

            // 词条颜色**只跟模组品质走**，不因为属性是哪种元素而变。
            //
            //    这里曾经有过一个「病毒粉 / 毒气青覆盖品质色」的机制（类注释里宣称过、
            //    但 switch 里从来没写 case，所以其实一直没生效）。我按注释补齐过一版，
            //    实机看下来是错的：同一张卡上的词条会因为元素种类蹦出两三种颜色，
            //    品质色反而被淹掉，玩家一眼分不出手上这张是铜卡还是金卡。
            //    元素的身份由词条名本身表达就够了，不需要再用颜色说一遍。
            int color = getModuleColor(item);
            MutableComponent line = Component.literal(prefix + valueText + " ")
                    .append(attributeName)
                    .withStyle(KuvaPalette.style(color));

            // 叠层词条追加玩家当前层数：卡面原先只写「至多 N 层」，
            //    玩家看不出这条词条现在到底生效了多少，容易低估它的强度。
            Component live = LiveStackView.liveStackSuffix(attributeKey, viewer);
            if (live != null) {
                line.append(live);
            }
            tooltip.add(number++, line);
        }

        tooltip.add(number, Component.translatable("kuvaweapon.item_type.tooltip")
                .withStyle(KuvaPalette.style(KuvaPalette.VALUE)));
    }

    private static int addRivenTooltips(List<Component> tooltip, ItemStack itemStack, int startIndex) {
        int trend = WeaponRivenModule.getTrend(itemStack);
        StringBuilder trendBar = new StringBuilder(15);
        for (int i = 0; i < trend; i++) { trendBar.append("●"); }
        for (int i = trend; i < 5; i++) { trendBar.append("○"); }
        tooltip.add(startIndex++,
                Component.translatable("kuvaweapon.item_type_riven_trend.tooltip")
                        // 子组件只带 BOLD、自身不设颜色，颜色靠组件树从外层继承——不要给它塞一个不含颜色的新 Style
                        .append(" ").append(Component.literal(trendBar.toString()).withStyle(TextFormatting.BOLD))
                        .withStyle(KuvaPalette.style(KuvaPalette.rarity(4))));
        int cycle = WeaponRivenModule.getCycle(itemStack);
        if (cycle > 0) {
            tooltip.add(startIndex++,
                    Component.translatable("kuvaweapon.item_type_riven_cycle.tooltip")
                            .append(" ").append(Component.literal(String.valueOf(cycle)).withStyle(TextFormatting.BOLD))
                            .withStyle(KuvaPalette.style(KuvaPalette.rarity(4))));
        }
        // 在安魂之融中显示洗卡所需赤毒（武器裂罅公式：min(cycle,8) + trend² - (trend-1)²）
        startIndex += ModuleLevelTooltipHelper.appendRivenCycleCostTooltipIfInEvolve(
                tooltip, startIndex, trend, cycle, false);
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
        if (item instanceof WeaponCommonModule) return KuvaPalette.rarity(0);     // 青铜
        if (item instanceof WeaponUncommonModule) return KuvaPalette.rarity(1);   // 白银
        if (item instanceof WeaponRareModule) return KuvaPalette.rarity(2);       // 黄金
        if (item instanceof WeaponPrimeModule) return KuvaPalette.rarity(3);      // Prime
        if (item instanceof WeaponRivenModule) return KuvaPalette.rarity(4);      // 裂罅
        // 防御性兜底：上面五个子类已穷尽全树所有 extends 本类的具体类型，实际走不到。
        return KuvaPalette.VALUE;
    }
}
