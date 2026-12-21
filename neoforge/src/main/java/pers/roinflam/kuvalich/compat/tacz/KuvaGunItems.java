package pers.roinflam.kuvalich.compat.tacz;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

public final class KuvaGunItems {
    public static final ResourceLocation ZARR = KuvaIds.of(Reference.MOD_ID, "kuva_zarr");
    public static final ResourceLocation NUKOR = KuvaIds.of(Reference.MOD_ID, "kuva_nukor");
    public static final ResourceLocation BRAMMA = KuvaIds.of(Reference.MOD_ID, "kuva_bramma");
    public static final ResourceLocation DRAKGOON = KuvaIds.of(Reference.MOD_ID, "kuva_drakgoon");
    private static final ResourceLocation[] PACK = java.util.Arrays.stream(KuvaGun.values())
            .map(gun -> KuvaIds.of(Reference.MOD_ID, gun.id)).toArray(ResourceLocation[]::new);
    private static volatile CommonGunIndex checked;
    private static final ResourceLocation AMMO_TAB = KuvaIds.of("tacz", "ammo");

    public static final ResourceLocation PRIMARY_AMMO = KuvaIds.of(Reference.MOD_ID, "kuva_zarr_charge");
    public static final ResourceLocation SECONDARY_AMMO = KuvaIds.of(Reference.MOD_ID, "kuva_nukor_cell");

    private KuvaGunItems() {}

    public static int projectiles(int base, float bonus, double roll) {
        if (!(bonus > 0) || !Float.isFinite(bonus) || base < 1) return base;
        float extra = bonus * base;
        int guaranteed = (int) extra;
        return base + guaranteed + (roll < extra - guaranteed ? 1 : 0);
    }

    // TaCZ 弹药栏列出全部枪包弹药、不看类型，数据层面去不掉，只能在建栏时拿掉，改由赤毒栏列出。
    public static void hideAmmo(BuildCreativeModeTabContentsEvent event) {
        if (!AMMO_TAB.equals(event.getTabKey().location())) return;
        var own = new java.util.ArrayList<ItemStack>();
        for (var stack : event.getParentEntries()) {
            if (KuvaArmory.ammoStack(stack)) own.add(stack);
        }
        for (var stack : event.getSearchEntries()) {
            if (KuvaArmory.ammoStack(stack) && !own.contains(stack)) own.add(stack);
        }
        own.forEach(stack -> event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
    }

    public static boolean loaded() {
        var index = TimelessAPI.getCommonGunIndex(ZARR).orElse(null);
        if (index == null) return false;
        // 资源重载会重建索引。不要在每次命中时遍历整套枪包。
        if (checked == index) return true;
        if (TimelessAPI.getCommonAmmoIndex(PRIMARY_AMMO).isEmpty()
                || TimelessAPI.getCommonAmmoIndex(SECONDARY_AMMO).isEmpty()) return false;
        for (var id : PACK) {
            if (TimelessAPI.getCommonGunIndex(id).isEmpty()) return false;
        }
        checked = index;
        return true;
    }
}
