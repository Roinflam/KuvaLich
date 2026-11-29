package pers.roinflam.kuvalich.utils;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 物品上本模组数据的唯一读写入口：键值、名字、身份、比较。业务代码不直接碰物品的组件。
 * 本模组的键全部放在 {@code minecraft:custom_data} 里，键名和 1.20.1 的 tag 一样。
 *
 * <p>读方法一律不建任何东西，缺键、类型不对时给调用方传的默认值。读出去的只有值或副本：
 * 物品复制是写时复制，副本和原件共用同一个 {@link CustomData}，谁把里面的 tag 原地改一下，所有副本一起变
 * （{@link #readRaw} 除外，回调只许读）。</p>
 *
 * <p>写一律走静态的 {@link CustomData#update}：每次换一个新的 {@link CustomData}，改空了整个组件去掉。
 * 留一个空组件的话它和「没有」不相等，两摞就合不拢了。</p>
 */
public final class KuvaItemData {

    private KuvaItemData() {
    }

    // 读：判有无

    public static boolean has(ItemStack stack, String key) {
        CompoundTag tag = raw(stack);
        return tag != null && tag.contains(key);
    }

    /** {@code tagType} 是 {@link Tag} 里的类型号，数值类不分具体类型时用 {@link Tag#TAG_ANY_NUMERIC} */
    public static boolean has(ItemStack stack, String key, int tagType) {
        CompoundTag tag = raw(stack);
        return tag != null && tag.contains(key, tagType);
    }

    public static boolean has(ItemStack stack, String sub, String key) {
        CompoundTag tag = sub(stack, sub);
        return tag != null && tag.contains(key);
    }

    public static boolean has(ItemStack stack, String sub, String key, int tagType) {
        CompoundTag tag = sub(stack, sub);
        return tag != null && tag.contains(key, tagType);
    }

    // 读：顶层键

    public static int getInt(ItemStack stack, String key, int def) {
        return intOf(raw(stack), key, def);
    }

    public static float getFloat(ItemStack stack, String key, float def) {
        return floatOf(raw(stack), key, def);
    }

    public static double getDouble(ItemStack stack, String key, double def) {
        return doubleOf(raw(stack), key, def);
    }

    public static boolean getBoolean(ItemStack stack, String key, boolean def) {
        return booleanOf(raw(stack), key, def);
    }

    public static String getString(ItemStack stack, String key, String def) {
        return stringOf(raw(stack), key, def);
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
    public static CompoundTag getCompoundCopy(ItemStack stack, String key) {
        CompoundTag tag = sub(stack, key);
        return tag == null ? new CompoundTag() : tag.copy();
    }

    /** 顶层列表的副本，{@code elementType} 同 {@link CompoundTag#getList}；没有或元素类型不符给空列表 */
    public static ListTag getListCopy(ItemStack stack, String key, int elementType) {
        CompoundTag tag = raw(stack);
        return tag == null ? new ListTag() : tag.getList(key, elementType).copy();
    }

    public static ListTag getListCopy(ItemStack stack, String sub, String key, int elementType) {
        CompoundTag tag = sub(stack, sub);
        return tag == null ? new ListTag() : tag.getList(key, elementType).copy();
    }

    /*
     * readRaw 登记表。回调拿到的是物品上的原 tag，不拷贝，只许读；只给每 tick / 每帧都要读、拷不起的地方用。
     * 新加调用点先登记在这里，源码检查照这张表放行：
     *   module/weapon/WeaponModuleHandler.java   getModules（射速每 tick 读 8 张卡）
     *   base/item/AbstractModule.java            getAttributes（每 tick 按卡读词条列表）
     */
    /**
     * 物品没有数据时直接给 {@code ifAbsent}，不建。回调的返回值不许是 {@link Tag}，
     * 别把原 tag 或它的子 tag 带出去：那份 tag 是所有副本共用的。
     */
    public static <T> T readRaw(ItemStack stack, Function<CompoundTag, T> reader, T ifAbsent) {
        CompoundTag tag = raw(stack);
        if (tag == null) {
            return ifAbsent;
        }
        T result = reader.apply(tag);
        if (result instanceof Tag) {
            throw new IllegalArgumentException("readRaw 的回调不许把 tag 带出去");
        }
        return result;
    }

    // 写

    /** 在一份副本上改，改完换上去；改空了整个组件去掉 */
    public static void update(ItemStack stack, Consumer<CompoundTag> edit) {
        if (stack == ItemStack.EMPTY) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, edit);
    }

    /**
     * 改顶层 {@code sub} 这个 compound：不存在或不是 compound 时给一个新的，改完挂回去。
     * 改空了也照样挂着，{@code kuvalich_weaponModules} 这类键是拿「有没有」当判据的。
     */
    public static void updateSub(ItemStack stack, String sub, Consumer<CompoundTag> edit) {
        update(stack, tag -> {
            CompoundTag child = tag.getCompound(sub);
            edit.accept(child);
            tag.put(sub, child);
        });
    }

    /** 删顶层键；一个都没有就什么都不做，不建 */
    public static void remove(ItemStack stack, String... keys) {
        CompoundTag tag = raw(stack);
        if (tag == null || !containsAny(tag, keys)) {
            return;
        }
        update(stack, t -> {
            for (String key : keys) {
                t.remove(key);
            }
        });
    }

    /** 删 {@code sub} 里的键；没有这个子 compound 或一个键都没有就什么都不做 */
    public static void removeSub(ItemStack stack, String sub, String... keys) {
        CompoundTag tag = sub(stack, sub);
        if (tag == null || !containsAny(tag, keys)) {
            return;
        }
        update(stack, t -> {
            CompoundTag child = t.getCompound(sub);
            for (String key : keys) {
                child.remove(key);
            }
            t.put(sub, child);
        });
    }

    /** 1.20.1 那份在这里把 tag 重新 setTag 一次、跑物品自己的校验；这边对应的是组件加载后的校验 */
    public static void reattach(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        stack.getItem().verifyComponentsAfterLoad(stack);
    }

    // 名字

    public static boolean hasName(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_NAME);
    }

    /** 自定义名字；没有给 null（不会退回物品默认名） */
    public static @Nullable Component getName(ItemStack stack) {
        return stack.get(DataComponents.CUSTOM_NAME);
    }

    /** 传 null 是去掉自定义名字 */
    public static void setName(ItemStack stack, @Nullable Component name) {
        if (stack == ItemStack.EMPTY) {
            return;
        }
        if (name == null) {
            stack.remove(DataComponents.CUSTOM_NAME);
        } else {
            stack.set(DataComponents.CUSTOM_NAME, name);
        }
    }

    // 身份、比较、剥离

    /**
     * 拿来当 memo 键的数据身份：同一个对象说明数据没换过。没有数据时是 null。
     * {@link CustomData} 不可变，每次写都换新对象，副本共用同一个，所以身份没变内容就没变。
     */
    public static @Nullable Object identity(ItemStack stack) {
        return stack.get(DataComponents.CUSTOM_DATA);
    }

    /**
     * 两件物品能不能叠：所有组件都相同，只额外把「没有 custom_data」和「custom_data 是空的」当成相同。
     * 只比 custom_data 不行：名字、附魔、耐久都在各自的组件里，会把名字不同的两件叠成一格、后放那件的名字就没了。
     */
    public static boolean sameData(ItemStack a, ItemStack b) {
        if (ItemStack.isSameItemSameComponents(a, b)) {
            return true;
        }
        if (!ItemStack.isSameItem(a, b)) {
            return false;
        }
        boolean emptyA = emptyCustomData(a);
        boolean emptyB = emptyCustomData(b);
        if (!emptyA && !emptyB) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(emptyA ? withoutCustomData(a) : a, emptyB ? withoutCustomData(b) : b);
    }

    /** 去掉全部数据（整个组件补丁）的副本：名字、附魔这些也一起去掉，只剩物品本身和数量 */
    public static ItemStack withoutData(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(stack.getItemHolder(), stack.getCount());
    }

    /**
     * 物品的组件补丁按 NBT 写出来有多少字节；没有补丁是 0，编码不出来给 {@link Integer#MAX_VALUE}（调用方会去掉它）。
     * 用的是只读显示那份注册表，只拿来估大小。
     */
    public static int dataSize(ItemStack stack) {
        if (stack.isEmpty() || stack.getComponentsPatch().isEmpty()) {
            return 0;
        }
        try {
            DataComponentPatch patch = stack.getComponentsPatch();
            Tag tag = DataComponentPatch.CODEC
                    .encodeStart(KuvaRegistries.access().createSerializationContext(NbtOps.INSTANCE), patch)
                    .getOrThrow();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            tag.write(new DataOutputStream(bytes));
            return bytes.size();
        } catch (IOException | RuntimeException e) {
            return Integer.MAX_VALUE;
        }
    }

    // 比较：原版口径

    /** 原版 isSameItemSameComponents：没有 custom_data 和空的 custom_data 不算同一种 */
    public static boolean sameItemSameData(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b);
    }

    // 嵌在物品里的物品列表

    /**
     * {@code sub} 里 {@code key} 这个列表逐条读出来，每条带结果；没有这个列表时给空表。
     * 读不出的那条带着原始 tag，调用方存回去时要原样写回。一格只放一堆，要拆堆的也算读不出。
     */
    public static List<KuvaStackIO.Loaded> readStacks(ItemStack stack, String sub, String key,
                                                      HolderLookup.Provider regs) {
        CompoundTag child = sub(stack, sub);
        if (child == null || !child.contains(key)) {
            return List.of();
        }
        ListTag list = child.getList(key, Tag.TAG_COMPOUND);
        List<KuvaStackIO.Loaded> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            out.add(KuvaStackIO.loadSingle(list.getCompound(i), regs));
        }
        return out;
    }

    /**
     * 整个换掉 {@code sub} 里的 {@code key} 列表，同层别的键不动。先全部序列化完再改物品，中途抛了物品不变
     */
    public static void writeStacks(ItemStack stack, String sub, String key, List<KuvaStackIO.Loaded> slots,
                                   HolderLookup.Provider regs) {
        ListTag list = new ListTag();
        for (KuvaStackIO.Loaded slot : slots) {
            list.add(KuvaStackIO.save(slot, regs));
        }
        updateSub(stack, sub, child -> child.put(key, list));
        reattach(stack);
    }

    // 整份数据（测试里看「有没有建」、键数和体积用）

    /** 物品带不带 custom_data */
    public static boolean hasData(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA);
    }

    /** 整份数据的副本；没有给空 compound */
    public static CompoundTag dataCopy(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    // 内部

    // 全模组只有这里拿 custom_data 里的原 tag，只读，不交出去
    @SuppressWarnings("deprecation")
    private static @Nullable CompoundTag raw(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.getUnsafe();
    }

    private static @Nullable CompoundTag sub(ItemStack stack, String sub) {
        CompoundTag tag = raw(stack);
        if (tag == null || !tag.contains(sub, Tag.TAG_COMPOUND)) {
            return null;
        }
        return tag.getCompound(sub);
    }

    private static boolean containsAny(CompoundTag tag, String[] keys) {
        for (String key : keys) {
            if (tag.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean emptyCustomData(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.isEmpty();
    }

    private static ItemStack withoutCustomData(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.remove(DataComponents.CUSTOM_DATA);
        return copy;
    }

    private static int intOf(@Nullable CompoundTag tag, String key, int def) {
        return tag != null && tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : def;
    }

    private static float floatOf(@Nullable CompoundTag tag, String key, float def) {
        return tag != null && tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(key) : def;
    }

    private static double doubleOf(@Nullable CompoundTag tag, String key, double def) {
        return tag != null && tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getDouble(key) : def;
    }

    private static boolean booleanOf(@Nullable CompoundTag tag, String key, boolean def) {
        return tag != null && tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : def;
    }

    private static String stringOf(@Nullable CompoundTag tag, String key, String def) {
        return tag != null && tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : def;
    }
}
