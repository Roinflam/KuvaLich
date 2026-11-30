package pers.roinflam.kuvalich.base.item;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.NonNullList;
import pers.roinflam.kuvalich.mc112.registry.CreativeModeTab;
import pers.roinflam.kuvalich.mc112.migration.LegacyWorld;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nonnull;
import java.util.*;
import net.minecraftforge.common.util.Constants;

/**
 * 模组基类
 * Module Base Class
 *
 * <p>2026-09-23 性能修复：{@link #getAttributes} 的哈希校验缓存已整体移除，改为直接解析。
 * 历史上这里先后有过两版缓存（完整 ItemStack NBT → 模组子 tag），都基于
 * "{@code hashCode()} 当索引 + {@code equals()} 防碰撞校验" 的思路，命中一次要递归遍历
 * 两遍模组子 tag（attributeList 的每个词条各算一次 hashCode、再 equals 一次），
 * 未命中还要再加一次 {@code copy()} 深拷贝存快照——而"递归遍历一遍 attributeList 取值"
 * 本身只需要一遍遍历。也就是说，命中时的缓存开销（两遍遍历）天然大于不缓存直接解析（一遍遍历），
 * 缓存在这个访问模式下无论命中与否都不可能是净赢。
 * 量级（人多的服务器上实测）：{@code WarframeEffects.onPlayerTick}
 * 调用链下，{@code getAttributes} 里 {@code CompoundTag.hashCode} + {@code CacheEntry.matches}
 * 两帧合计约 0.02 ms/tick，约占这条链的四分之一。
 * 直接解析后 {@code getAttributes} 退化成纯函数（无副作用、无跨调用状态），
 * 输出内容与旧实现相同（旧缓存命中时已用 equals 保证内容一致），不存在旧版两次修过的哈希碰撞类问题。</p>
 */
public abstract class AbstractModule extends Item {

    public AbstractModule() {
        setMaxStackSize(1); // 设置最大堆叠数为1 / Set max stack size to 1
    }

    private static final String MODULE_TAG = Reference.MOD_ID + "_modules";

    public abstract boolean isWarframe();

    @Override
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }

    // 1.12.2：搜索页和 JEI 逐个物品要子物品，不经过本模组那一页的生成器；从生成器里挑出自己的，两边列的卡才一样
    @Override
    public void getSubItems(@Nonnull CreativeTabs tab, @Nonnull NonNullList<ItemStack> items) {
        if (!(getCreativeTab() instanceof CreativeModeTab)) {
            super.getSubItems(tab, items);
            return;
        }
        if (!isInCreativeTab(tab)) {
            return;
        }
        NonNullList<ItemStack> all = NonNullList.create();
        // 1.12.2：CreativeTabs 上的这个方法只在客户端有，经自己的子类调才不会在专用服上找不到
        ((CreativeModeTab) getCreativeTab()).displayAllRelevantItems(all);
        for (ItemStack stack : all) {
            if (stack.getItem() == this) {
                items.add(stack);
            }
        }
    }

    // ========== 原有方法（API已更新）==========

    public static boolean isRandom(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return false;
        }
        return KuvaItemData.getBoolean(itemStack, MODULE_TAG, "Random", false);
    }

    public static void setRandom(ItemStack itemStack, boolean random) {
        if (itemStack == null || itemStack.isEmpty()) {
            return;
        }
        KuvaItemData.updateSub(itemStack, MODULE_TAG, t -> t.setBoolean("Random", random));
    }

    /**
     * 读取模组的属性集合（直接解析，无缓存）
     *
     * <p>2026-09-23：不再缓存。见类头 javadoc——这里的哈希校验缓存命中一次要遍历两遍
     * attributeList（hashCode + equals），比直接解析一遍还贵，缓存不了了之。
     * 纯函数：只读 {@code <modid>_modules} 子 tag 的 attributeList，无副作用。</p>
     *
     * @param itemStack 模组物品栈
     * @return 属性键值对集合，无模组数据时返回空集合
     */
    public static Set<Map.Entry<String, Double>> getAttributes(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return Collections.emptySet();
        }

        return KuvaItemData.readRaw(itemStack, tag -> {
            if (!tag.hasKey(MODULE_TAG, Constants.NBT.TAG_COMPOUND)) {
                return Collections.<Map.Entry<String, Double>>emptySet();
            }
            Map<String, Double> attributeMap = new LinkedHashMap<>();
            NBTTagList attributeList = tag.getCompoundTag(MODULE_TAG).getTagList("attributeList", Constants.NBT.TAG_COMPOUND);

            for (int i = 0; i < attributeList.tagCount(); i++) {
                NBTTagCompound attributeTag = attributeList.getCompoundTagAt(i);
                attributeMap.put(
                        attributeTag.getString("attributeType"),
                        attributeTag.getDouble("attributeValue")
                );
            }

            return attributeMap.entrySet();
        }, Collections.emptySet());
    }

    public static void addAttributes(ItemStack itemStack, String attributeType, double attributeValue) {
        if (itemStack == null || itemStack.isEmpty()) {
            return;
        }

        KuvaItemData.updateSub(itemStack, MODULE_TAG, kuvalichModule -> {
            NBTTagList attributeList = kuvalichModule.getTagList("attributeList", Constants.NBT.TAG_COMPOUND);

            NBTTagCompound attributeTag = new NBTTagCompound();
            attributeTag.setString("attributeType", attributeType);
            attributeTag.setDouble("attributeValue", attributeValue);
            attributeList.appendTag(attributeTag);

            kuvalichModule.setTag("attributeList", attributeList);
        });
    }

    public static void setType(ItemStack itemStack, String type) {
        if (itemStack == null || itemStack.isEmpty()) {
            return;
        }
        KuvaItemData.updateSub(itemStack, MODULE_TAG, t -> {
            t.setString("type", type);
            t.setInteger(FORMAT_KEY, FORMAT_VERSION);
        });
    }

    /*
     * 1.12.2：2.0.0 存的卡只有 type、没有格式戳，凭这个认出老卡，老卡在从 2.0.0 升上来的世界里恒按当前等级上限算。
     * 格式戳只在 setType 里写（源码检查拦着别处写 type），这样新版产出的卡一定带戳，等级系统关着时掉的新卡打开后照样是 1 级。
     * 读的时候判、不补写等级：补写会把上限冻在当时的数上。
     */
    private static final String FORMAT_KEY = "Fmt";
    private static final int FORMAT_VERSION = 2;
    private static final String LEVEL_KEY = "ModuleLevel";

    public static boolean isLegacyCard(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty() || !LegacyWorld.isLegacyWorld()) {
            return false;
        }
        return KuvaItemData.has(itemStack, MODULE_TAG, "type")
                && !KuvaItemData.has(itemStack, MODULE_TAG, FORMAT_KEY)
                && !KuvaItemData.has(itemStack, MODULE_TAG, LEVEL_KEY);
    }

    public static String getType(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return "";
        }
        return KuvaItemData.getString(itemStack, MODULE_TAG, "type", "");
    }

    // ========== 冲突标签系统（API已更新）==========

    public static void setConflictTags(ItemStack itemStack, List<String> tags) {
        if (itemStack == null || itemStack.isEmpty() || tags == null || tags.isEmpty()) {
            return;
        }

        NBTTagList tagList = new NBTTagList();

        for (String tag : tags) {
            if (tag != null && !tag.isEmpty()) {
                tagList.appendTag(new NBTTagString(tag));
            }
        }

        KuvaItemData.updateSub(itemStack, MODULE_TAG, t -> t.setTag("conflictTags", tagList));
    }

    public static void setConflictTags(ItemStack itemStack, String... tags) {
        setConflictTags(itemStack, Arrays.asList(tags));
    }

    public static List<String> getConflictTags(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return Collections.emptyList();
        }

        if (!KuvaItemData.has(itemStack, MODULE_TAG, "conflictTags")) {
            return Collections.emptyList();
        }

        NBTTagList tagList = KuvaItemData.getListCopy(itemStack, MODULE_TAG, "conflictTags", Constants.NBT.TAG_STRING);
        List<String> result = new ArrayList<>();

        for (int i = 0; i < tagList.tagCount(); i++) {
            result.add(tagList.getStringTagAt(i));
        }

        return result;
    }

    public static boolean hasConflict(ItemStack stack1, ItemStack stack2) {
        if (stack1 == null || stack1.isEmpty() || stack2 == null || stack2.isEmpty()) {
            return false;
        }

        // ========== 1. 检查type冲突（原有逻辑）==========
        String type1 = getType(stack1);
        String type2 = getType(stack2);
        if (!type1.isEmpty() && !type2.isEmpty() && type1.equals(type2)) {
            return true;
        }

        // ========== 2. 检查冲突标签（双向）==========
        List<String> tags1 = getConflictTags(stack1);
        List<String> tags2 = getConflictTags(stack2);

        for (String tag1 : tags1) {
            if (tags2.contains(tag1)) {
                return true;
            }
        }

        return false;
    }

    // ========== 缓存管理 ==========

    /**
     * 2026-09-23：{@link #getAttributes} 的哈希校验缓存已整体移除（见类头 javadoc），
     * 本方法保留为空实现，只为不去动 {@code KuvaLich.java} 里那个每 5 分钟跑一次的
     * 后台 {@code Timer}（不在主线程/tick 路径上，不属于本次优化范围，改动它没有收益
     * 反而多一处要核对的 diff）。
     */
    public static void cleanExpiredCache() {
        // no-op：缓存已移除
    }
}
