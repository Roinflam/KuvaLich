package pers.roinflam.kuvalich.client.gui.codex;

import net.minecraft.client.Minecraft;
import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.registry.CreativeModeTab;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import net.minecraft.client.util.ITooltipFlag;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.config.custom.CustomModuleManager;
import pers.roinflam.kuvalich.item.module.weapon.*;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 模组图鉴数据提供器
 * Module Codex Data Provider
 *
 * <p>性能修复（本次）：{@code searchableText} 改为<b>惰性构建</b>。</p>
 *
 * <p>问题：原实现在 {@code CodexEntry} 构造时就调用 {@code getTooltipLines}
 * 拼接可搜索文本。而 {@code getTooltipLines} 会反过来触发本 mod 自己的
 * tooltip 事件处理器（→ {@code WeaponModuleHandler.onItemTooltip} →
 * {@code getModules} → 8 次 {@code ItemStack.of} NBT 反序列化 →
 * {@code AbstractModule.getAttributes}），同时还会触发整合包里所有其它 mod
 * 注册的 {@code ItemTooltipEvent} 监听器。
 * 全部模组数百个条目在 {@link #ensureInitialized()} 里一次性构建，
 * 导致<b>首次打开图鉴必然明显卡顿一下</b>。</p>
 *
 * <p>修复：只在用户真正输入搜索词、需要匹配该条目时才构建一次并缓存。
 * 不搜索就完全不产生这笔开销；即使搜索，也只在首次输入时摊销一次。
 * 搜索结果与原来完全一致（文本内容、大小写处理均未改变）。</p>
 *
 * <p>discoveryKey = type + ":" + rarityOrder，区分不同品质的同type模组。</p>
 */
public class ModuleCodexData {

    public static final int RARITY_ORDER_COMMON = 0;
    public static final int RARITY_ORDER_UNCOMMON = 1;
    public static final int RARITY_ORDER_RARE = 2;
    public static final int RARITY_ORDER_EPIC = 3;

    private static volatile List<CodexEntry> cachedWeaponModules = null;
    private static volatile List<CodexEntry> cachedWarframeModules = null;
    private static volatile boolean initialized = false;

    /**
     * 图鉴条目
     */
    public static class CodexEntry {
        /** 满级展示用ItemStack */
        public final ItemStack displayStack;
        /** 模组type唯一标识 */
        public final String moduleType;
        /** 稀有度 */
        public final EnumRarity rarity;
        /** 稀有度排序权重 */
        public final int rarityOrder;
        /**
         * 发现记录键（type:rarityOrder 格式，区分不同品质的同type模组）
         */
        public final String discoveryKey;

        /**
         * 可搜索文本（小写，包含名称 + 全部 Tooltip 行）
         *
         * <p>惰性构建：构造时为 null，首次调用 {@link #getSearchableText()} 时才生成并缓存。
         * 外部<b>必须</b>通过 {@link #getSearchableText()} 访问，不要直接读本字段。</p>
         */
        private String searchableText;

        /**
         * 构造图鉴条目
         *
         * @param stack       原始模组物品栈
         * @param rarityOrder 稀有度排序权重（0=青铜 1=白银 2=黄金 3=Prime）
         */
        public CodexEntry(ItemStack stack, int rarityOrder) {
            this.displayStack = stack.copy();
            if (ModuleLevelHelper.isLevelSystemEnabled()) {
                ModuleLevelHelper.setModuleLevel(this.displayStack, ModuleLevelHelper.getMaxLevel());
            }
            this.moduleType = AbstractModule.getType(stack);
            this.rarity = stack.getRarity();
            this.rarityOrder = rarityOrder;
            // 组合键：type + ":" + rarityOrder / Compound key
            this.discoveryKey = this.moduleType + ":" + rarityOrder;
            // 不在构造时构建 searchableText，避免打开图鉴时批量触发 tooltip 计算
            this.searchableText = null;
        }

        /**
         * 获取可搜索文本（惰性构建 + 缓存）
         *
         * <p>只在用户实际输入搜索词并需要匹配本条目时才会触发构建，
         * 之后一直复用缓存结果。</p>
         *
         * <p>线程安全说明：图鉴界面只在客户端渲染主线程访问，无需同步。
         * 即使发生极端的重复构建，结果也是幂等的（同样的输入产生同样的文本）。</p>
         *
         * @return 小写的可搜索文本（物品名称 + 全部 Tooltip 行）
         */
        public String getSearchableText() {
            if (searchableText == null) {
                searchableText = buildSearchText(displayStack);
            }
            return searchableText;
        }

        /**
         * 构建可搜索文本：物品名称 + 全部Tooltip行，小写连接
         *
         * @param stack 展示用物品栈
         * @return 小写可搜索文本
         */
        private static String buildSearchText(ItemStack stack) {
            StringBuilder sb = new StringBuilder();
            // 物品显示名称 / Item display name
            sb.append(plain(stack.getDisplayName()).toLowerCase());
            try {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.player != null) {
                    // 获取完整Tooltip（与游戏内一致，其他模组的修改也会包含）
                    List<String> lines = stack.getTooltip(
                            mc.player, ITooltipFlag.TooltipFlags.NORMAL);
                    for (String line : lines) {
                        sb.append(' ').append(plain(line).toLowerCase());
                    }
                }
            } catch (Exception ignored) {
                // 获取Tooltip失败时仅用名称搜索
            }
            return sb.toString();
        }

        // 1.12.2 的名字和提示行是带 § 码的字符串，去掉才和 1.20.1 的 getString() 一样只剩字
        private static String plain(String s) {
            String stripped = TextFormatting.getTextWithoutFormattingCodes(s);
            return stripped == null ? "" : stripped;
        }
    }

    public static List<CodexEntry> getWeaponModules() {
        ensureInitialized();
        return cachedWeaponModules;
    }

    public static List<CodexEntry> getWarframeModules() {
        ensureInitialized();
        return cachedWarframeModules;
    }

    /**
     * 丢弃图鉴缓存，下一次访问时重建
     *
     * <p>必须 {@code synchronized}，且三个字段必须 {@code volatile}：本方法是被
     * Forge 的<b>配置监视线程</b>调用的（见 {@code ClientSetup.onConfigReload}），
     * 而 {@link #ensureInitialized()} 在渲染线程上用 synchronized 块重建缓存。
     * 两者不在同一把锁上就构不成 happens-before —— 渲染线程可能读到「initialized 仍是 true、
     * 但 cached 列表已被置 null」的中间态（NPE），或者反过来一直看不到失效、
     * 配置热重载对图鉴静默不生效。</p>
     *
     * <p>仓库里 {@code OreDropRules} 对同类场景已经专门加过 volatile 并写明了原因，
     * 说明 ModConfigEvent 在本工程里确实会在非主线程触发。</p>
     */
    public static synchronized void invalidateCache() {
        initialized = false;
        cachedWeaponModules = null;
        cachedWarframeModules = null;
    }

    /**
     * 提前把图鉴数据建好
     *
     * <p>为什么需要它：{@link #ensureInitialized()} 这条链路是<b>同步</b>的 ——
     * {@code ModuleCodexScreen.init()} → {@code onSearchChanged()} →
     * {@code getWeaponModules()} → 本类初始化 → {@code forceInitModuleLists()}
     * → 八个原型池 {@code initializeModuleList()}（每个几十到上百个 register，
     * 每个 register 都在 new ItemStack 并写 NBT）→ 再各建一遍 CodexEntry 列表。
     * 而 {@code Minecraft.setScreen} 是在客户端渲染线程上同步调用的，
     * 于是「按键打开图鉴」会当场卡一下（实测量级 20~35ms）。</p>
     *
     * <p>做法是在<b>进入世界时</b>先跑一遍：那时玩家正在看加载画面，
     * 同样的耗时完全感知不到；之后打开图鉴 {@code initialized} 已经是 true，
     * 直接返回。</p>
     *
     * <p>为什么不丢到后台线程：这条链路会 new 大量 ItemStack 并读注册表与配置，
     * 在非主线程上碰这些东西是另一类风险。把耗时挪到「不被感知的时刻」
     * 比挪到「另一个线程」稳妥得多。</p>
     */
    public static void prewarm() {
        ensureInitialized();
    }

    private static synchronized void ensureInitialized() {
        if (initialized) return;
        try {
            forceInitModuleLists();
            cachedWeaponModules = buildWeaponModuleList();
            cachedWarframeModules = buildWarframeModuleList();
            initialized = true;
            LogUtil.debug("模组图鉴数据初始化完成 - 武器: " + cachedWeaponModules.size()
                    + ", 战甲: " + cachedWarframeModules.size());
        } catch (Exception e) {
            LogUtil.error("模组图鉴数据初始化失败", e);
            cachedWeaponModules = new ArrayList<>();
            cachedWarframeModules = new ArrayList<>();
        }
    }

    /**
     * 强制初始化各模组类的静态 itemStackList
     * 远程客户端可能尚未触发创造标签构建，列表为空
     */
    private static void forceInitModuleLists() {
        CreativeModeTab.Output noOp = (stack, visibility) -> {};
        if (WeaponCommonModule.itemStackList.isEmpty()) WeaponCommonModule.registerCreativeTabItems(noOp);
        if (WeaponUncommonModule.itemStackList.isEmpty()) WeaponUncommonModule.registerCreativeTabItems(noOp);
        if (WeaponRareModule.itemStackList.isEmpty()) WeaponRareModule.registerCreativeTabItems(noOp);
        if (WeaponPrimeModule.itemStackList.isEmpty()) WeaponPrimeModule.registerCreativeTabItems(noOp);
        if (WarframeCommonModule.itemStackList.isEmpty()) WarframeCommonModule.registerCreativeTabItems(noOp);
        if (WarframeUncommonModule.itemStackList.isEmpty()) WarframeUncommonModule.registerCreativeTabItems(noOp);
        if (WarframeRareModule.itemStackList.isEmpty()) WarframeRareModule.registerCreativeTabItems(noOp);
        if (WarframePrimeModule.itemStackList.isEmpty()) WarframePrimeModule.registerCreativeTabItems(noOp);
    }

    // ==================== 列表构建 ====================

    private static List<CodexEntry> buildWeaponModuleList() {
        List<CodexEntry> entries = new ArrayList<>();
        collectFromList(WeaponCommonModule.itemStackList, RARITY_ORDER_COMMON, entries);
        collectFromList(WeaponUncommonModule.itemStackList, RARITY_ORDER_UNCOMMON, entries);
        collectFromList(WeaponRareModule.itemStackList, RARITY_ORDER_RARE, entries);
        collectFromList(WeaponPrimeModule.itemStackList, RARITY_ORDER_EPIC, entries);
        try {
            CustomModuleManager mgr = CustomModuleManager.getInstance();
            for (int r = 0; r <= 3; r++) {
                EnumRarity rarity = r == 0 ? EnumRarity.COMMON : r == 1 ? EnumRarity.UNCOMMON : r == 2 ? EnumRarity.RARE : EnumRarity.EPIC;
                List<ItemStack> custom = new ArrayList<>();
                mgr.addCustomItemModulesToCreativeTab(custom, rarity);
                collectFromList(custom, r, entries);
            }
        } catch (Exception ignored) {}
        entries.sort(Comparator.comparingInt(e -> e.rarityOrder));
        return entries;
    }

    private static List<CodexEntry> buildWarframeModuleList() {
        List<CodexEntry> entries = new ArrayList<>();
        collectFromList(WarframeCommonModule.itemStackList, RARITY_ORDER_COMMON, entries);
        collectFromList(WarframeUncommonModule.itemStackList, RARITY_ORDER_UNCOMMON, entries);
        collectFromList(WarframeRareModule.itemStackList, RARITY_ORDER_RARE, entries);
        collectFromList(WarframePrimeModule.itemStackList, RARITY_ORDER_EPIC, entries);
        try {
            CustomModuleManager mgr = CustomModuleManager.getInstance();
            for (int r = 0; r <= 3; r++) {
                EnumRarity rarity = r == 0 ? EnumRarity.COMMON : r == 1 ? EnumRarity.UNCOMMON : r == 2 ? EnumRarity.RARE : EnumRarity.EPIC;
                List<ItemStack> custom = new ArrayList<>();
                mgr.addCustomWarframeModulesToCreativeTab(custom, rarity);
                collectFromList(custom, r, entries);
            }
        } catch (Exception ignored) {}
        entries.sort(Comparator.comparingInt(e -> e.rarityOrder));
        return entries;
    }

    private static void collectFromList(List<ItemStack> src, int rarityOrder, List<CodexEntry> target) {
        if (src == null) return;
        for (ItemStack stack : src) {
            if (stack == null || stack.isEmpty()) continue;
            if (AbstractModule.isRandom(stack)) continue;
            String type = AbstractModule.getType(stack);
            if (type == null || type.isEmpty()) continue;
            target.add(new CodexEntry(stack, rarityOrder));
        }
    }

    // ==================== 工具 ====================

    /**
     * 稀有度显示名（纯文本，不带颜色）
     *
     * <p><b>这里原先返回的是带 § 颜色码的字符串</b>（{@code §e青铜 / §9白银 /
     * §6黄金 / §bPrime}），而同一个类里的 {@link #getRarityColor(int)} 给的是
     * 青铜色 / 银色 / 金色 / 青 —— 两套对不上：青铜被标成黄色、白银被标成蓝色。
     * 图鉴的分组标题同时用到这两者，结果同一行里「青铜」两个字是黄的、
     * 它左边的品质角标却是青铜色，同一件事说了两种颜色。</p>
     *
     * <p>现在名字只负责给字、颜色一律由 {@link #getRarityColor(int)} 决定，
     * 两者不可能再漂移。（tooltip 的品质色早先也已经统一到同一张表，
     * 见 {@code KuvaPalette.rarity(int)}。）</p>
     *
     * @param order 品质序号：0=青铜 1=白银 2=黄金 3=Prime
     * @return 纯文本名字
     */
    public static String getRarityName(int order) {
        switch (order) {
            case 0: return "青铜";
            case 1: return "白银";
            case 2: return "黄金";
            case 3: return "Prime";
            default: return "???";
        }
    }

    /** 稀有度指示器颜色（已发现）*/
    public static int getRarityColor(int order) {
        switch (order) {
            case 0: return 0xFFCD7F32;   // 青铜
            case 1: return 0xFFC0C0C0;   // 银
            case 2: return 0xFFFFD700;   // 金
            case 3: return 0xFF55FFFF;   // 青
            default: return 0xFFFFFFFF;
        }
    }

    /** 稀有度指示器颜色（未发现，暗色）*/
    public static int getRarityColorDim(int order) {
        switch (order) {
            case 0: return 0xFF3D2610;
            case 1: return 0xFF303030;
            case 2: return 0xFF4D4000;
            case 3: return 0xFF1A4D4D;
            default: return 0xFF333333;
        }
    }
}
