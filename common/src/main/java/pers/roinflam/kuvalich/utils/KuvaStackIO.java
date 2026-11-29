package pers.roinflam.kuvalich.utils;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 物品的存档和网络读写。存进玩家数据、嵌在武器里的物品都走这里，不直接调 {@code ItemStack.save / parse}。
 *
 * <p>{@code regs} 一律传玩家或世界的 {@code registryAccess()}：只含内置注册表的那份里没有附魔，
 * 存读时附魔会被剥掉。</p>
 *
 * <p>读不出的（所属模组没装、id 改了名、组件解析出错）由 {@link #load} 原样带回原始 tag，调用方要留着、
 * 存回去时写原样，发东西和留东西都按 {@link Loaded#unreadable()} 判，不另写判法。</p>
 */
public final class KuvaStackIO {

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    /** 1.20.1 存档的数据版本；嵌在模组自己数据里的物品原版修复器修不到，读的时候从这一版修上来 */
    public static final int LEGACY_DATA_VERSION = 3465;
    /** 1.21.1 物品编码里数量的上限，超过的编码直接失败 */
    public static final int MAX_COUNT = 99;

    private static final int LOGGED_LIMIT = 512;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private KuvaStackIO() {
    }

    /**
     * 读出来的一格：要么是物品（可能是空的），要么读不出、带着原始 tag。
     *
     * @param raw   读不出时是原始 tag 的副本，读得出时为 null
     * @param extra 旧存档里数量超过 {@link #MAX_COUNT} 的一堆拆出来的余下几堆；别的情况都是空表
     */
    public record Loaded(ItemStack stack, @Nullable CompoundTag raw, List<ItemStack> extra) {

        public Loaded {
            stack = stack == null ? ItemStack.EMPTY : stack;
            extra = extra == null ? List.of() : List.copyOf(extra);
        }

        public Loaded(ItemStack stack, @Nullable CompoundTag raw) {
            this(stack, raw, List.of());
        }

        public static Loaded of(ItemStack stack) {
            return new Loaded(stack, null);
        }

        public static Loaded unreadable(CompoundTag raw) {
            return new Loaded(ItemStack.EMPTY, raw);
        }

        public boolean unreadable() {
            return raw != null;
        }

        /** 读出来的全部物品（本格那堆加拆出来的），空的不算；读不出给空表 */
        public List<ItemStack> all() {
            if (unreadable() || stack.isEmpty() && extra.isEmpty()) {
                return List.of();
            }
            List<ItemStack> out = new ArrayList<>(1 + extra.size());
            if (!stack.isEmpty()) {
                out.add(stack);
            }
            out.addAll(extra);
            return out;
        }
    }

    /**
     * 空物品存成空 compound（1.21.1 的 {@code ItemStack.save} 遇空物品直接抛）。
     * 编码失败退一步只存 id 和数量并记 error，异常不往外冒：冒到存玩家档那一层，这个人整份档都存不上。
     */
    public static CompoundTag save(ItemStack stack, HolderLookup.Provider regs) {
        if (stack == null || stack.isEmpty()) {
            return new CompoundTag();
        }
        int count = stack.getCount();
        try {
            // 数量超过编码上限时按 1 件编码再把数量写回去，读的时候拆堆
            ItemStack toEncode = count > MAX_COUNT ? stack.copyWithCount(1) : stack;
            Tag tag = toEncode.save(regs);
            if (!(tag instanceof CompoundTag compound)) {
                throw new IllegalStateException("物品编码出来不是 compound：" + tag);
            }
            if (count > MAX_COUNT) {
                compound.putInt("count", count);
            }
            return compound;
        } catch (RuntimeException e) {
            CompoundTag fallback = new CompoundTag();
            fallback.putString("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            fallback.putInt("count", count);
            LOGGER.error("物品存不下来，只留了 id 和数量：{}", fallback, e);
            return fallback;
        }
    }

    /** 读不出的写回原样，别的照常存。带拆出来的余堆的不收：只存本格会把余堆丢掉 */
    public static CompoundTag save(Loaded slot, HolderLookup.Provider regs) {
        if (slot.unreadable()) {
            return slot.raw().copy();
        }
        if (!slot.extra().isEmpty()) {
            throw new IllegalArgumentException("这一格还带着拆出来的余堆，不能只存本格");
        }
        return save(slot.stack(), regs);
    }

    /**
     * 读一条。空 compound、id 是空或 air 的是空物品（旧版把读不出的存成过 {@code {id:"minecraft:air",Count:2b,tag:...}}，
     * 当成读不出会锁死那一格）。有 {@code Count} 的是 1.20.1 的格式，先过原版修复器再解析；数量 ≤ 0 是空。
     * 解析报了错的一律算读不出，哪怕有部分结果：部分结果是把认不出的附魔、组件剥掉以后剩下的东西。
     */
    public static Loaded load(CompoundTag tag, HolderLookup.Provider regs) {
        if (tag == null || tag.isEmpty() || airId(tag.getString("id"))) {
            return Loaded.of(ItemStack.EMPTY);
        }
        boolean legacy = legacyFormat(tag);
        int count;
        if (legacy) {
            // 1.20.1 按 byte 读数量
            count = tag.getByte("Count");
        } else if (!tag.contains("count")) {
            count = 1;
        } else if (tag.contains("count", Tag.TAG_ANY_NUMERIC)) {
            count = tag.getInt("count");
        } else {
            return unreadable(tag, "数量不是数字");
        }
        if (count <= 0) {
            return Loaded.of(ItemStack.EMPTY);
        }

        CompoundTag work;
        if (legacy) {
            try {
                Tag fixed = DataFixers.getDataFixer()
                        .update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, tag.copy()),
                                LEGACY_DATA_VERSION, currentDataVersion())
                        .getValue();
                if (!(fixed instanceof CompoundTag compound)) {
                    return unreadable(tag, "修复后不是 compound");
                }
                work = compound;
            } catch (RuntimeException e) {
                return unreadable(tag, "修复旧格式出错：" + e);
            }
        } else {
            work = tag.copy();
        }
        // 先按 1 件解析，数量自己补：编码里的数量上限是 99，旧档里可能更多
        work.putInt("count", 1);

        DataResult<ItemStack> result;
        try {
            result = ItemStack.CODEC.parse(regs.createSerializationContext(NbtOps.INSTANCE), work);
        } catch (RuntimeException e) {
            return unreadable(tag, "解析出错：" + e);
        }
        if (result.error().isPresent()) {
            return unreadable(tag, result.error().get().message());
        }
        ItemStack one = result.result().orElse(ItemStack.EMPTY);
        if (one.isEmpty()) {
            return unreadable(tag, "解析出来是空的");
        }
        if (count <= MAX_COUNT) {
            return Loaded.of(one.copyWithCount(count));
        }
        List<ItemStack> extra = new ArrayList<>();
        int left = count - MAX_COUNT;
        while (left > 0) {
            int n = Math.min(MAX_COUNT, left);
            extra.add(one.copyWithCount(n));
            left -= n;
        }
        return new Loaded(one.copyWithCount(MAX_COUNT), null, extra);
    }

    /**
     * 固定格子用（一格只放一堆）：读出来要拆堆的整条算读不出、原样留着，免得写回时只剩本格那堆。
     */
    public static Loaded loadSingle(CompoundTag tag, HolderLookup.Provider regs) {
        Loaded r = load(tag, regs);
        return r.extra().isEmpty() ? r : Loaded.unreadable(tag.copy());
    }

    /** 1.20.1 存的格式（带 {@code Count}）；1.21.1 写出来的是 {@code count} */
    public static boolean legacyFormat(CompoundTag tag) {
        return tag.contains("Count");
    }

    public static int currentDataVersion() {
        return SharedConstants.getCurrentVersion().getDataVersion().getVersion();
    }

    private static Loaded unreadable(CompoundTag tag, String why) {
        String line = why + "：" + tag;
        if (LOGGED.size() >= LOGGED_LIMIT) {
            LOGGED.clear();
        }
        // 同一条读不出的会被反复读（收件箱巡检、背包扫描），每条记一次
        if (LOGGED.add(line)) {
            LOGGER.error("物品读不出，原样保留：{}", line);
        }
        return Loaded.unreadable(tag.copy());
    }

    private static boolean airId(String id) {
        if (id.isEmpty()) {
            return true;
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && rl.equals(BuiltInRegistries.ITEM.getKey(Items.AIR));
    }

    // 三个带物品的包都由平台层给 RegistryFriendlyByteBuf，签名照旧写父类
    public static void write(FriendlyByteBuf buf, ItemStack stack) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(registryBuf(buf), stack == null ? ItemStack.EMPTY : stack);
    }

    public static ItemStack read(FriendlyByteBuf buf) {
        return ItemStack.OPTIONAL_STREAM_CODEC.decode(registryBuf(buf));
    }

    private static RegistryFriendlyByteBuf registryBuf(FriendlyByteBuf buf) {
        if (buf instanceof RegistryFriendlyByteBuf registryBuf) {
            return registryBuf;
        }
        throw new IllegalArgumentException("读写物品要带注册表的缓冲（RegistryFriendlyByteBuf），拿到的是 " + buf.getClass().getName());
    }
}
