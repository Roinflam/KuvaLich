package pers.roinflam.kuvalich.loot;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.module.warframe.WarframeModuleHandler;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 「这块方块算不算矿石」与「这份掉落该不该被放大」的判定
 *
 * <p><b>为什么不能只看 {@code forge:ores}</b>：实测整合包里有 58 个方块的战利品表在用
 * 原版时运公式 {@code minecraft:ore_drops}，其中 <b>23 个不在 {@code forge:ores}</b>。
 * 滑稽纪元的 {@code huajiage:ore_huaji} 就是其中之一 —— 它只进了
 * {@code mineable/pickaxe}、{@code needs_diamond_tool}、{@code beacon_base_blocks}
 * 三个 tag，整合包层面也没有补。只靠 tag 判定会把这一大片全漏掉。</p>
 *
 * <p>所以判定是三层：<b>本模组自己的 block tag ∪ 配置白名单 − 配置黑名单</b>。
 * tag 走数据包，整合包作者可以直接覆盖；白名单走配置，不会玩数据包的人也能加。</p>
 *
 * @author RoinFlam
 */
public final class OreDropRules {

    /**
     * 本模组自己的矿石 tag
     *
     * <p>随包的 json 默认 include {@code forge:ores}，再单独补上那些没进 forge tag 的矿。
     * 整合包要增删，覆盖这个 tag 就行，不用动配置。</p>
     */
    public static final TagKey<Block> MINING_MULTIPLIER_ORES =
            TagKey.create(Registries.BLOCK, KuvaIds.of(Reference.MOD_ID, "mining_multiplier_ores"));

    /**
     * Forge 的 {@code forge:ores}，防自我复制那道闸单独再认一次：整合包把上面的 tag 整个覆盖掉时它还在。
     * Fabric 上这个 tag 是空的，那边靠上面的 tag 里追加的 {@code #c:ores}。
     */
    public static final TagKey<Block> FORGE_ORES =
            TagKey.create(Registries.BLOCK, KuvaIds.of("forge", "ores"));

    /**
     * 配置列表解析后的缓存；配置重载时置空
     *
     * <p>必须 {@code volatile}：{@link #invalidateCache()} 由 {@code ModConfigEvent} 触发，
     * 而 Forge 对「运行期外部改动了 toml」派发的是<b>配置文件监视线程</b>；
     * 读这两个缓存的 {@link #isApplicableOre} 却跑在服务端主线程（挖矿时的战利品结算）。
     * 两个线程之间没有可见性保证的话，表现就是「改完配置保存了，游戏里不生效」。</p>
     */
    private static volatile Set<ResourceLocation> whitelistCache;
    private static volatile Set<ResourceLocation> blacklistCache;

    private OreDropRules() {
    }

    /** 配置重载后调用，丢掉解析缓存 */
    public static void invalidateCache() {
        whitelistCache = null;
        blacklistCache = null;
    }

    /**
     * 这块方块要不要吃挖矿倍率
     *
     * @param state 被挖掉的方块
     * @return 算矿石返回 true
     */
    public static boolean isApplicableOre(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null) {
            return false;
        }
        // 黑名单优先级最高：整合包要排除某个「其实不该算矿」的方块时，不必去改 tag
        if (blacklist().contains(id)) {
            return false;
        }
        return state.is(MINING_MULTIPLIER_ORES) || whitelist().contains(id);
    }

    /**
     * 这一份掉落物要不要被放大
     *
     * <p><b>这是防自我复制的闸</b>。三种情况必须跳过，否则就是无限刷：</p>
     * <ol>
     *   <li>掉落物<b>就是方块自己</b> —— 精准采集最典型，挖一个钻石矿掉十个钻石矿，
     *       摆回去再挖，永动机。</li>
     *   <li>掉落物是<b>另一个可放置的矿石方块</b> —— 有些模组的矿掉的是「粗矿方块」
     *       而那玩意儿能摆回地上再挖，一样能刷。</li>
     * </ol>
     *
     * <p>精准采集本身在 {@link #applyMiningMultiplier} 里另有一道判定：
     * 两道都留着，是因为有些模组的精准采集不走原版战利品表分支。</p>
     *
     * @param drop  掉落物
     * @param state 被挖掉的方块
     * @return 该放大返回 true
     */
    public static boolean isMultipliableDrop(ItemStack drop, BlockState state) {
        if (drop.isEmpty()) {
            return false;
        }
        if (!(drop.getItem() instanceof BlockItem blockItem)) {
            // 不是方块物品 —— 钻石、红石粉、粗铁这类，放心乘
            return true;
        }
        Block dropped = blockItem.getBlock();
        if (dropped == state.getBlock()) {
            return false;
        }
        // 掉出来的还是个矿 → 能摆回去再挖，同样是自己刷自己
        return !dropped.defaultBlockState().is(MINING_MULTIPLIER_ORES)
                && !whitelist().contains(BuiltInRegistries.BLOCK.getKey(dropped))
                && !dropped.defaultBlockState().is(FORGE_ORES);
    }

    /**
     * 挖矿倍率的结算：战利品表（含原版时运）算完之后，对玩家亲手挖的矿再乘一次。
     * 平台在战利品表出结果的地方调，返回的就是最终掉落。
     */
    public static ObjectArrayList<ItemStack> applyMiningMultiplier(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!ModConfig.KUVA_LICH.enableOreDropMultiplier.get()) {
            return loot;
        }

        // 精准采集直接放行。挖矿倍率放大的是「矿产」，精准采集掉的是矿石方块本体，
        //    放大它就是摆回去再挖的永动机。isMultipliableDrop 里还有一道
        //    「掉落物就是方块自己」的判定兜底，两道都留着是因为有些模组的精准采集
        //    不走原版战利品表的那个分支。
        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        if (tool != null && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) {
            return loot;
        }

        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || !isApplicableOre(state)) {
            return loot;
        }

        // 必须是玩家亲手挖的。TNT、爬行者、其它模组的区域破坏都拿不到 THIS_ENTITY
        //    或不是玩家 —— 放行它们，否则可以用炸药刷矿。
        Entity breaker = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (!(breaker instanceof Player player)) {
            return loot;
        }

        double multiplier = multiplierFor(player);
        if (multiplier <= 1.0) {
            return loot;
        }

        ObjectArrayList<ItemStack> out = new ObjectArrayList<>(loot.size());
        for (ItemStack stack : loot) {
            if (!isMultipliableDrop(stack, state)) {
                out.add(stack);
                continue;
            }
            addMultiplied(out, stack, multiplier, context);
        }
        return out;
    }

    /**
     * 取这名玩家当前的挖矿倍率
     *
     * @return 最终倍率；1.0 表示没有加成
     */
    private static double multiplierFor(Player player) {
        HashMap<String, Double> attributes = WarframeModuleHandler.getCachedAttributes(player);
        WarframeModuleHandler.applyWarframeKillStackEffects(player, attributes);

        double raw = attributes.getOrDefault("oreDropMultiplier", 0.0);
        if (Math.abs(raw) < 1.0e-6) {
            return 1.0;
        }
        // 与战利品掉落倍率同一套语义：配置里的百分比是「这条词条实际生效多少」
        double effectPercent = ModConfig.KUVA_LICH.oreDropEffectMultiplier.get() / 100.0;
        return 1.0 + raw * effectPercent;
    }

    /**
     * 按倍率放大一份掉落，并按堆叠上限拆成若干份
     *
     * <p>小数部分按概率进位 —— 不这么做的话 ×1.3 会被整数截断成 ×1，
     * 低倍率区间整条词条形同虚设。</p>
     *
     * <p>拆分只是<b>把总量分成几摞</b>，总数一件不少（作者明确说挖矿倍率不封顶）。
     * 不拆的话会造出一个数量超过 {@code maxStackSize} 的 ItemStack，
     * 捡起来的行为在各模组背包里不一致。</p>
     */
    private static void addMultiplied(ObjectArrayList<ItemStack> out, ItemStack stack,
                                      double multiplier, LootContext context) {
        // 进位要对「数量」做，不能对「倍率」做。
        //    对倍率取整的话，+30% 会变成「70% 概率原样、30% 概率翻倍」——
        //    期望值虽然一样，方差却大得多，手感是「大部分时候没反应，偶尔爆一堆」。
        //    对数量取整则是 3 × 1.3 = 3.9 → 九成出 4 个，稳定得多，
        //    也和战利品倍率（WarframeEffectHandler.onLivingDrops）的算法保持一致。
        double scaled = stack.getCount() * multiplier;
        int total = (int) scaled;
        if (context.getRandom().nextDouble() < scaled - total) {
            total++;
        }
        if (total <= stack.getCount()) {
            out.add(stack);
            return;
        }

        int max = Math.max(1, stack.getMaxStackSize());
        while (total > 0) {
            int size = Math.min(total, max);
            ItemStack part = stack.copy();
            part.setCount(size);
            out.add(part);
            total -= size;
        }
    }

    // ==================== 配置列表解析 ====================

    // 先读进局部变量再判空：字段是 volatile，若直接「判一次、再读一次」，
    //    两次读之间正好被配置监视线程 invalidateCache() 置空，就会返回 null。
    private static Set<ResourceLocation> whitelist() {
        Set<ResourceLocation> cached = whitelistCache;
        if (cached == null) {
            cached = parse(ModConfig.KUVA_LICH.oreDropWhitelist.get());
            whitelistCache = cached;
        }
        return cached;
    }

    private static Set<ResourceLocation> blacklist() {
        Set<ResourceLocation> cached = blacklistCache;
        if (cached == null) {
            cached = parse(ModConfig.KUVA_LICH.oreDropBlacklist.get());
            blacklistCache = cached;
        }
        return cached;
    }

    /** 把配置里的字符串解析成方块 id；写错的条目直接忽略，不因为一行笔误让整份配置失效 */
    private static Set<ResourceLocation> parse(List<? extends String> raw) {
        Set<ResourceLocation> out = new HashSet<>();
        for (String s : raw) {
            if (s == null || s.isBlank()) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(s.trim());
            if (id != null) {
                out.add(id);
            }
        }
        return out;
    }
}
