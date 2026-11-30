package pers.roinflam.kuvalich.utils;

import net.minecraft.nbt.NBTTagCompound;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import javax.annotation.Nullable;
import com.github.bsideup.jabel.Desugar;

/**
 * 物品的存档和网络读写。存进玩家数据、嵌在武器里的物品都走这里，不直接调 {@code ItemStack.save / of}。
 *
 * <p>1.12.2 没有注册表访问器，1.20.1 的 {@code regs} 参数去掉了。</p>
 *
 * <p>读不出的（所属模组没装）由 {@link #load} 原样带回原始 tag，调用方要留着、存回去时写原样，
 * 发东西和留东西都按 {@link Loaded#unreadable()} 判，不另写判法。</p>
 */
public final class KuvaStackIO {

    private KuvaStackIO() {
    }

    /**
     * 读出来的一格：要么是物品（可能是空的），要么读不出、带着原始 tag。
     *
     * @param raw 读不出时是原始 tag 的副本，读得出时为 null
     */
    public @Desugar record Loaded(ItemStack stack, @Nullable NBTTagCompound raw) {

        public static Loaded of(ItemStack stack) {
            return new Loaded(stack == null ? ItemStack.EMPTY : stack, null);
        }

        public static Loaded unreadable(NBTTagCompound raw) {
            return new Loaded(ItemStack.EMPTY, raw);
        }

        public boolean unreadable() {
            return raw != null;
        }
    }

    /**
     * 空物品照旧写成 id 为 {@code minecraft:air} 的占位。
     * 1.12.2：writeToNBT 直接挂物品自己的 tag 对象，不拷贝，整份拷一次再交出去，改返回值碰不到原物品。
     */
    public static NBTTagCompound save(ItemStack stack) {
        return stack.writeToNBT(new NBTTagCompound()).copy();
    }

    /** 读不出的写回原样，别的照常存 */
    public static NBTTagCompound save(Loaded slot) {
        return slot.unreadable() ? slot.raw().copy() : save(slot.stack());
    }

    // 数量大于 0 却读成空，就是物品 id 认不出来；数量 ≤ 0 的本来就是空的。
    // id 本身是空或 air 的也算空：旧版把读不出的存成过 {id:"minecraft:air",Count:2b,tag:...}，当成读不出会锁死那一格
    // 1.12.2：new ItemStack(nbt) 直接拿 nbt 里的 tag 子对象当物品的 tag，不拷贝就和原始数据是同一个对象
    public static Loaded load(NBTTagCompound tag) {
        ItemStack stack = construct(tag.copy());
        if (stack.isEmpty() && tag.getByte("Count") > 0 && !airId(tag.getString("id"))) {
            return Loaded.unreadable(tag.copy());
        }
        return Loaded.of(stack);
    }

    // 同 1.20.1 的 ItemStack.of：构造时抛异常的当空，再由上面的判据算成读不出、原样留着
    private static ItemStack construct(NBTTagCompound tag) {
        try {
            return new ItemStack(tag);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    private static boolean airId(String id) {
        if (id.isEmpty()) {
            return true;
        }
        return new ResourceLocation(id).equals(Item.REGISTRY.getNameForObject(Items.AIR));
    }

    // Forge 下 writeItem 写的是 getShareTag 之后的 tag，换别的写法字节会变
    public static void write(FriendlyByteBuf buf, ItemStack stack) {
        buf.writeItem(stack);
    }

    public static ItemStack read(FriendlyByteBuf buf) {
        return buf.readItem();
    }
}
