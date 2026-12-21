package pers.roinflam.kuvalich.nemesis;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;

/**
 * 1.12.2 没有枪包：只有 1.20.1 停用枪包时的那一支。13～31 号仍然算远程档案编号，读取时退回近战。
 */
public final class KuvaArmory {
    // 档案编号与奖励池位置分开。旧近战保留 0～12，停用枪包时电锯仍占 32。
    public static final int ZARR = 13;
    public static final int NUKOR = 14;
    public static final int GHOULSAW = 32;

    private KuvaArmory() {}

    public static int size() {
        return GHOULSAW + 1;
    }

    public static boolean ranged(int index) {
        return index >= ZARR && index < GHOULSAW;
    }

    public static boolean gunsEnabled() {
        return false;
    }

    public static int poolSize() {
        return gunsEnabled() ? size() : ZARR + 1;
    }

    public static int pick(long seed) {
        int count = poolSize();
        int slot = LichProfile.weaponIndex(seed, count);
        return count != size() && slot == ZARR ? GHOULSAW : slot;
    }

    private static Item melee(int index) {
        if (index == GHOULSAW) return KuvaLichItems.KUVA_GHOULSAW.get();
        return index >= 0 && index < KuvaLichItems.KUVA_WEAPONS.size()
                ? KuvaLichItems.KUVA_WEAPONS.get(index) : null;
    }

    // 1.20.1 带枪的玄骸在关包后仍能完成。只在读取时退回近战，不重写其身份。
    public static int available(int index) {
        if (!ranged(index) || gunsEnabled()) return index;
        return KuvaLichItems.KUVA_WEAPONS.indexOf(index == ZARR
                ? KuvaLichItems.KUVA_SHILDEG.get() : KuvaLichItems.ARCA_TITRON.get());
    }

    public static String id(int index) {
        Item item = ranged(index) ? null : melee(index);
        return item == null || item.getRegistryName() == null ? "" : item.getRegistryName().getResourcePath();
    }

    public static Component name(int index) {
        Item item = ranged(index) ? null : melee(index);
        return item == null ? Component.empty() : Component.translatable(item.getUnlocalizedName());
    }

    public static int index(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        if (stack.getItem() == KuvaLichItems.KUVA_GHOULSAW.get()) return GHOULSAW;
        return KuvaLichItems.KUVA_WEAPONS.indexOf(stack.getItem());
    }

    public static ItemStack stack(int index) {
        index = available(index);
        Item item = melee(index);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    public static ItemStack reward(int index, String element, int level) {
        Item item = melee(available(index));
        return item == null ? ItemStack.EMPTY : KuvaWeaponUtil.getItem(item, element, level);
    }
}
