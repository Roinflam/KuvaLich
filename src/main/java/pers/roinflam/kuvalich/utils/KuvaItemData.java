package pers.roinflam.kuvalich.utils;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTBase;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraftforge.common.util.Constants;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 物品上本模组数据的唯一读写入口：键值、名字、身份、比较。业务代码不直接碰物品的 tag。
 *
 * <p>读方法一律不建 tag：鼠标划过的每件物品都会被读，以前用会建 tag 的写法给泥土、圆石塞过空 {@code {}}，
 * 划过和没划过的两摞从此合不拢。缺键、类型不对时给调用方传的默认值。读出去的只有值或副本，
 * 不交出物品上的原 tag（{@link #readRaw} 除外）。</p>
 *
 * <p>写方法在物品原有的 tag 上改，没有就建；改空了也不去掉 tag，和以前一样。</p>
 */
public final class KuvaItemData {

    private KuvaItemData() {
    }

    // 读：判有无

    public static boolean has(ItemStack stack, String key) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.contains(key);
    }

    /** {@code tagType} 是 {@link Tag} 里的类型号，数值类不分具体类型时用 {@link Tag#TAG_ANY_NUMERIC} */
    public static boolean has(ItemStack stack, String key, int tagType) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.contains(key, tagType);
    }

    public static boolean has(ItemStack stack, String sub, String key) {
        NBTTagCompound tag = sub(stack, sub);
        return tag != null && tag.contains(key);
    }

    public static boolean has(ItemStack stack, String sub, String key, int tagType) {
        NBTTagCompound tag = sub(stack, sub);
        return tag != null && tag.contains(key, tagType);
    }

    // 读：顶层键

    public static int getInt(ItemStack stack, String key, int def) {
        return intOf(stack.getTagCompound(), key, def);
    }

    public static float getFloat(ItemStack stack, String key, float def) {
        return floatOf(stack.getTagCompound(), key, def);
    }

    public static double getDouble(ItemStack stack, String key, double def) {
        return doubleOf(stack.getTagCompound(), key, def);
    }

    public static boolean getBoolean(ItemStack stack, String key, boolean def) {
        return booleanOf(stack.getTagCompound(), key, def);
    }

    public static String getString(ItemStack stack, String key, String def) {
        return stringOf(stack.getTagCompound(), key, def);
    }

    // 读：子 compound 里的键（子键不存在或不是 compound 时给默认值）

    public static int getInt(ItemStack stack, String sub, String key, int def) {
        return intOf(sub(stack, sub), key, def);
    }

    public static float getFloat(ItemStack stack, String sub, String key, float def) {
        return floatOf(sub(stack, sub), key, def);
    }

    public static double getDouble(ItemStack stack, String sub, String key, double def) {
        return doubleOf(sub(stack, sub), key, def);
    }

    public static boolean getBoolean(ItemStack stack, String sub, String key, boolean def) {
        return booleanOf(sub(stack, sub), key, def);
    }

    public static String getString(ItemStack stack, String sub, String key, String def) {
        return stringOf(sub(stack, sub), key, def);
    }

    // 读：副本

    /** 顶层 compound 的副本；没有就给一个新的空 compound */
    public static NBTTagCompound getCompoundCopy(ItemStack stack, String key) {
        NBTTagCompound tag = sub(stack, key);
        return tag == null ? new NBTTagCompound() : tag.copy();
    }

    /** 顶层列表的副本，{@code elementType} 同 {@link CompoundTag#getList}；没有或元素类型不符给空列表 */
    public static NBTTagList getListCopy(ItemStack stack, String key, int elementType) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? new NBTTagList() : tag.getTagList(key, elementType).copy();
    }

    public static NBTTagList getListCopy(ItemStack stack, String sub, String key, int elementType) {
        NBTTagCompound tag = sub(stack, sub);
        return tag == null ? new NBTTagList() : tag.getTagList(key, elementType).copy();
    }

    /*
     * readRaw 登记表。回调拿到的是物品上的原 tag，不拷贝，只许读；只给每 tick / 每帧都要读、拷不起的地方用。
     * 新加调用点先登记在这里，源码检查照这张表放行：
     *   module/weapon/WeaponModuleHandler.java   getModules（射速每 tick 读 8 张卡）
     *   base/item/AbstractModule.java            getAttributes（每 tick 按卡读词条列表）
     */
    /**
     * 物品没有 tag 时直接给 {@code ifAbsent}，不建。回调的返回值不许是 {@link Tag}，
     * 别把原 tag 或它的子 tag 带出去。
     */
    public static <T> T readRaw(ItemStack stack, Function<NBTTagCompound, T> reader, T ifAbsent) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return ifAbsent;
        }
        T result = reader.apply(tag);
        if (result instanceof NBTBase) {
            throw new IllegalArgumentException("readRaw 的回调不许把 tag 带出去");
        }
        return result;
    }

    // 写

    /** 在物品的 tag 上改（没有就建） */
    public static void update(ItemStack stack, Consumer<NBTTagCompound> edit) {
        edit.accept(stack.getOrCreateTag());
    }

    /**
     * 改顶层 {@code sub} 这个 compound：不存在或不是 compound 时给一个新的，改完挂回去。
     * 改空了也照样挂着，{@code kuvalich_weaponModules} 这类键是拿「有没有」当判据的。
     */
    public static void updateSub(ItemStack stack, String sub, Consumer<NBTTagCompound> edit) {
        NBTTagCompound tag = stack.getOrCreateTag();
        NBTTagCompound child = tag.getCompoundTag(sub);
        edit.accept(child);
        tag.put(sub, child);
    }

    /** 删顶层键；物品没有 tag 就什么都不做，不建 */
    public static void remove(ItemStack stack, String... keys) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return;
        }
        for (String key : keys) {
            tag.remove(key);
        }
    }

    /** 删 {@code sub} 里的键；没有 tag 或没有这个子 compound 就什么都不做 */
    public static void removeSub(ItemStack stack, String sub, String... keys) {
        NBTTagCompound tag = sub(stack, sub);
        if (tag == null) {
            return;
        }
        for (String key : keys) {
            tag.remove(key);
        }
    }

    /**
     * 把物品现有的 tag 原样再 setTag 一次。setTag 会顺带把耐久归一（补上 {@code Damage}）、
     * 跑一遍物品自己的 verifyTagAfterLoad，有几处写方法以前一直这么收尾，留着保持一样。
     */
    public static void reattach(ItemStack stack) {
        stack.setTagCompound(stack.getTagCompound());
    }

    // 名字

    public static boolean hasName(ItemStack stack) {
        return stack.hasCustomHoverName();
    }

    /** 自定义名字；没有给 null（不会退回物品默认名） */
    public static @Nullable Component getName(ItemStack stack) {
        return stack.hasCustomHoverName() ? stack.getDisplayName() : null;
    }

    /** 传 null 是去掉自定义名字 */
    public static void setName(ItemStack stack, @Nullable Component name) {
        stack.setHoverName(name);
    }

    // 身份、比较、剥离

    /**
     * 拿来当 memo 键的数据身份：同一个对象说明数据没换过。没有数据时是 null。
     * 原地改不会换身份，用它的地方本来就靠超时兜底。
     */
    public static @Nullable Object identity(ItemStack stack) {
        return stack.getTagCompound();
    }

    /** 两件物品的数据算不算同一种（能不能叠）：没有 tag 和空 tag 算同一种，能力也要兼容 */
    public static boolean sameData(ItemStack a, ItemStack b) {
        if (a.hasTagCompound() != b.hasTagCompound()) {
            return false;
        }
        return (!a.hasTagCompound() || a.getTagCompound().equals(b.getTagCompound())) && capsCompatible(a, b);
    }

    /** 去掉全部数据的副本 */
    public static ItemStack withoutData(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setTagCompound(null);
        return copy;
    }

    /** 数据按网络 / 存档格式写出来有多少字节；没有 tag 是 0 */
    public static int dataSize(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return 0;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            tag.write(new DataOutputStream(bytes));
            return bytes.size();
        } catch (IOException e) {
            return Integer.MAX_VALUE;
        }
    }

    // 比较：原版口径、能力

    /** 原版 isSameItemSameTags：没有 tag 和空 tag 不算同一种，不比能力 */
    public static boolean sameItemSameData(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    // 两件物品的附加数据（Forge 的能力）能不能叠，由平台在入口里注入：Forge 是 areCapsCompatible，Fabric 一律兼容。
    // 没注入就调用直接报错，不能默认当兼容，否则能力数据不同的两件会叠成一格、后放进来那件的数据就丢了
    private static volatile BiPredicate<ItemStack, ItemStack> capsCompatibility;

    public static void setCapsCompatibility(BiPredicate<ItemStack, ItemStack> rule) {
        capsCompatibility = rule;
    }

    private static boolean capsCompatible(ItemStack a, ItemStack b) {
        BiPredicate<ItemStack, ItemStack> rule = capsCompatibility;
        if (rule == null)
            throw new IllegalStateException("KuvaItemHandler.setCapsCompatibility 还没调过，平台入口里要先注入叠堆的能力比较");
        return rule.test(a, b);
    }

    // 嵌在物品里的物品列表

    /**
     * {@code sub} 里 {@code key} 这个列表逐条读出来，每条带结果；没有这个列表时给空表。
     * 读不出的那条带着原始 tag，调用方存回去时要原样写回。
     */
    public static List<KuvaStackIO.Loaded> readStacks(ItemStack stack, String sub, String key,
                                                      HolderLookup.Provider regs) {
        NBTTagCompound child = sub(stack, sub);
        if (child == null || !child.contains(key)) {
            return Compat.listOf();
        }
        NBTTagList list = child.getTagList(key, Constants.NBT.TAG_COMPOUND);
        List<KuvaStackIO.Loaded> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            out.add(KuvaStackIO.load(list.getCompoundTag(i), regs));
        }
        return out;
    }

    /**
     * 整个换掉 {@code sub} 里的 {@code key} 列表，同层别的键不动。先全部序列化完再改物品，中途抛了物品不变
     */
    public static void writeStacks(ItemStack stack, String sub, String key, List<KuvaStackIO.Loaded> slots,
                                   HolderLookup.Provider regs) {
        NBTTagList list = new NBTTagList();
        for (KuvaStackIO.Loaded slot : slots) {
            list.add(KuvaStackIO.save(slot, regs));
        }
        updateSub(stack, sub, child -> child.put(key, list));
        reattach(stack);
    }

    // 整份数据（测试里看「有没有建 tag」、键数和体积用）

    /** 物品带不带数据；空 tag 也算带 */
    public static boolean hasData(ItemStack stack) {
        return stack.hasTagCompound();
    }

    /** 整份数据的副本；没有给空 compound */
    public static NBTTagCompound dataCopy(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? new NBTTagCompound() : tag.copy();
    }

    // 内部

    private static @Nullable NBTTagCompound sub(ItemStack stack, String sub) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.contains(sub, Constants.NBT.TAG_COMPOUND)) {
            return null;
        }
        return tag.getCompoundTag(sub);
    }

    private static int intOf(@Nullable NBTTagCompound tag, String key, int def) {
        return tag != null && tag.contains(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getInt(key) : def;
    }

    private static float floatOf(@Nullable NBTTagCompound tag, String key, float def) {
        return tag != null && tag.contains(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getFloat(key) : def;
    }

    private static double doubleOf(@Nullable NBTTagCompound tag, String key, double def) {
        return tag != null && tag.contains(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getDouble(key) : def;
    }

    private static boolean booleanOf(@Nullable NBTTagCompound tag, String key, boolean def) {
        return tag != null && tag.contains(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : def;
    }

    private static String stringOf(@Nullable NBTTagCompound tag, String key, String def) {
        return tag != null && tag.contains(key, Constants.NBT.TAG_STRING) ? tag.getString(key) : def;
    }
}
