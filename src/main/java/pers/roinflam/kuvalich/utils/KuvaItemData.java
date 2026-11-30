package pers.roinflam.kuvalich.utils;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.text.Style;
import pers.roinflam.kuvalich.mc112.text.TranslatableContents;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
        return tag != null && tag.hasKey(key);
    }

    /** {@code tagType} 是 {@link Constants.NBT} 里的类型号，数值类不分具体类型时用 {@link Constants.NBT#TAG_ANY_NUMERIC} */
    public static boolean has(ItemStack stack, String key, int tagType) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.hasKey(key, tagType);
    }

    public static boolean has(ItemStack stack, String sub, String key) {
        NBTTagCompound tag = sub(stack, sub);
        return tag != null && tag.hasKey(key);
    }

    public static boolean has(ItemStack stack, String sub, String key, int tagType) {
        NBTTagCompound tag = sub(stack, sub);
        return tag != null && tag.hasKey(key, tagType);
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

    /** 顶层列表的副本，{@code elementType} 同 {@link NBTTagCompound#getTagList}；没有或元素类型不符给空列表 */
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
     *   module/weapon/WeaponModuleHandler.java   getModules（射速每 tick 读 8 张卡；读出的卡和武器共用 NBT，不许写，调用点另有登记表）
     *   base/item/AbstractModule.java            getAttributes（每 tick 按卡读词条列表）
     */
    /**
     * 物品没有 tag 时直接给 {@code ifAbsent}，不建。回调的返回值不许是 {@link NBTBase}，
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
        edit.accept(orCreateTag(stack));
    }

    /**
     * 改顶层 {@code sub} 这个 compound：不存在或不是 compound 时给一个新的，改完挂回去。
     * 改空了也照样挂着，{@code kuvalich_weaponModules} 这类键是拿「有没有」当判据的。
     */
    public static void updateSub(ItemStack stack, String sub, Consumer<NBTTagCompound> edit) {
        NBTTagCompound tag = orCreateTag(stack);
        NBTTagCompound child = tag.getCompoundTag(sub);
        edit.accept(child);
        tag.setTag(sub, child);
    }

    /** 删顶层键；物品没有 tag 就什么都不做，不建 */
    public static void remove(ItemStack stack, String... keys) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return;
        }
        for (String key : keys) {
            tag.removeTag(key);
        }
    }

    /** 删 {@code sub} 里的键；没有 tag 或没有这个子 compound 就什么都不做 */
    public static void removeSub(ItemStack stack, String sub, String... keys) {
        NBTTagCompound tag = sub(stack, sub);
        if (tag == null) {
            return;
        }
        for (String key : keys) {
            tag.removeTag(key);
        }
    }

    /**
     * 把物品现有的 tag 原样再 setTag 一次。setTag 会顺带把耐久归一（补上 {@code Damage}）、
     * 跑一遍物品自己的 verifyTagAfterLoad，有几处写方法以前一直这么收尾，留着保持一样。
     * 1.12.2：耐久不在 tag 里，setTagCompound 只是挂回去，等于什么都不做。
     */
    public static void reattach(ItemStack stack) {
        stack.setTagCompound(stack.getTagCompound());
    }

    // 名字

    /*
     * 1.12.2 的 display.Name 是纯字符串，不是 JSON 文本。名字是不带参数、不带样式的单个翻译键时写 display.LocName，
     * 由各端按自己的语言现翻（2.0.0 的随机卡就是这么存的）；别的转成带 § 格式码的字符串写进 Name，RGB 就近落 16 色。
     * 两个键同时只留一个。
     */
    public static boolean hasName(ItemStack stack) {
        NBTTagCompound display = sub(stack, "display");
        return display != null && (display.hasKey("Name", Constants.NBT.TAG_STRING)
                || display.hasKey("LocName", Constants.NBT.TAG_STRING));
    }

    /** 自定义名字；没有给 null（不会退回物品默认名） */
    public static @Nullable Component getName(ItemStack stack) {
        NBTTagCompound display = sub(stack, "display");
        if (display == null) {
            return null;
        }
        if (display.hasKey("Name", Constants.NBT.TAG_STRING)) {
            return Component.literal(display.getString("Name"));
        }
        if (display.hasKey("LocName", Constants.NBT.TAG_STRING)) {
            return Component.translatable(display.getString("LocName"));
        }
        return null;
    }

    /** 传 null 是去掉自定义名字 */
    public static void setName(ItemStack stack, @Nullable Component name) {
        // 和 1.20.1 的 setHoverName 一样：去名字时 display 也照建，不顺手清掉空的 display
        NBTTagCompound display = stack.getOrCreateSubCompound("display");
        display.removeTag("Name");
        display.removeTag("LocName");
        if (name == null) {
            return;
        }
        if (name.getContents() instanceof TranslatableContents tc && tc.getArgs().length == 0
                && name.getSiblings().isEmpty() && name.getStyle().isEmpty()) {
            display.setString("LocName", tc.getKey());
        } else {
            display.setString("Name", legacyText(name));
        }
    }

    private static String legacyText(Component name) {
        StringBuilder out = new StringBuilder();
        boolean[] styled = {false};
        name.visit((style, text) -> {
            if (text.isEmpty()) {
                return Optional.empty();
            }
            String codes = legacyCodes(style);
            if (styled[0]) {
                out.append(TextFormatting.RESET);
            }
            out.append(codes).append(text);
            styled[0] = !codes.isEmpty();
            return Optional.empty();
        }, Style.EMPTY);
        return out.toString();
    }

    private static String legacyCodes(Style style) {
        StringBuilder codes = new StringBuilder();
        if (style.getColor() != null) {
            codes.append(style.getColor().toLegacy());
        }
        if (style.isObfuscated()) {
            codes.append(TextFormatting.OBFUSCATED);
        }
        if (style.isBold()) {
            codes.append(TextFormatting.BOLD);
        }
        if (style.isStrikethrough()) {
            codes.append(TextFormatting.STRIKETHROUGH);
        }
        if (style.isUnderlined()) {
            codes.append(TextFormatting.UNDERLINE);
        }
        if (style.isItalic()) {
            codes.append(TextFormatting.ITALIC);
        }
        return codes.toString();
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
        if (hasTag(a) != hasTag(b)) {
            return false;
        }
        return (!hasTag(a) || a.getTagCompound().equals(b.getTagCompound())) && capsCompatible(a, b);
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
            CompressedStreamTools.write(tag, new DataOutputStream(bytes));
            // 1.12.2 的 write 只有包内可见，这里写的带类型号和空名字头（1 + 2 字节），减掉才和 1.20.1 的 tag.write 一样
            return bytes.size() - 3;
        } catch (IOException e) {
            return Integer.MAX_VALUE;
        }
    }

    // 比较：原版口径、能力

    /** 原版 isSameItemSameTags：没有 tag 和空 tag 不算同一种，不比能力 */
    // 1.12.2：同一种物品还要比 metadata（1.20.1 拍平以后 metadata 拆成了不同的物品，耐久挪进了 tag）
    public static boolean sameItemSameData(ItemStack a, ItemStack b) {
        if (a.getItem() != b.getItem()) {
            return false;
        }
        if (a.isEmpty() && b.isEmpty()) {
            return true;
        }
        return a.getMetadata() == b.getMetadata() && Objects.equals(a.getTagCompound(), b.getTagCompound());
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
    public static List<KuvaStackIO.Loaded> readStacks(ItemStack stack, String sub, String key) {
        NBTTagCompound child = sub(stack, sub);
        if (child == null || !child.hasKey(key)) {
            return Compat.listOf();
        }
        NBTTagList list = child.getTagList(key, Constants.NBT.TAG_COMPOUND);
        List<KuvaStackIO.Loaded> out = new ArrayList<>(list.tagCount());
        for (int i = 0; i < list.tagCount(); i++) {
            out.add(KuvaStackIO.load(list.getCompoundTagAt(i)));
        }
        return out;
    }

    /**
     * 整个换掉 {@code sub} 里的 {@code key} 列表，同层别的键不动。先全部序列化完再改物品，中途抛了物品不变
     */
    public static void writeStacks(ItemStack stack, String sub, String key, List<KuvaStackIO.Loaded> slots) {
        NBTTagList list = new NBTTagList();
        for (KuvaStackIO.Loaded slot : slots) {
            list.appendTag(KuvaStackIO.save(slot));
        }
        updateSub(stack, sub, child -> child.setTag(key, list));
        reattach(stack);
    }

    // 整份数据（测试里看「有没有建 tag」、键数和体积用）

    /** 物品带不带数据；空 tag 也算带 */
    public static boolean hasData(ItemStack stack) {
        return hasTag(stack);
    }

    /** 整份数据的副本；没有给空 compound */
    public static NBTTagCompound dataCopy(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? new NBTTagCompound() : tag.copy();
    }

    // 内部

    // 1.20.1 的 hasTag：空 tag 不算有；1.12.2 的 hasTagCompound 只看是不是 null
    private static boolean hasTag(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return !stack.isEmpty() && tag != null && !tag.hasNoTags();
    }

    private static NBTTagCompound orCreateTag(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        return tag;
    }

    private static @Nullable NBTTagCompound sub(ItemStack stack, String sub) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(sub, Constants.NBT.TAG_COMPOUND)) {
            return null;
        }
        return tag.getCompoundTag(sub);
    }

    private static int intOf(@Nullable NBTTagCompound tag, String key, int def) {
        return tag != null && tag.hasKey(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getInteger(key) : def;
    }

    private static float floatOf(@Nullable NBTTagCompound tag, String key, float def) {
        return tag != null && tag.hasKey(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getFloat(key) : def;
    }

    private static double doubleOf(@Nullable NBTTagCompound tag, String key, double def) {
        return tag != null && tag.hasKey(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getDouble(key) : def;
    }

    private static boolean booleanOf(@Nullable NBTTagCompound tag, String key, boolean def) {
        return tag != null && tag.hasKey(key, Constants.NBT.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : def;
    }

    private static String stringOf(@Nullable NBTTagCompound tag, String key, String def) {
        return tag != null && tag.hasKey(key, Constants.NBT.TAG_STRING) ? tag.getString(key) : def;
    }
}
