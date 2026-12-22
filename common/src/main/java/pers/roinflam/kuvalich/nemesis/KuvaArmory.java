package pers.roinflam.kuvalich.nemesis;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.compat.tacz.TaczGunEnhanceUtil;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.module.weapon.KuvaShot;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;

import java.util.function.BooleanSupplier;

@EventBusSubscriber
public final class KuvaArmory {
    // 档案编号与奖励池位置分开。旧近战保留 0～12，停用枪包时电锯仍占 32。
    public static final int ZARR = 13;
    public static final int NUKOR = 14;
    public static final int GHOULSAW = 32;
    private static final ResourceLocation GUN = KuvaIds.of("tacz", "modern_kinetic_gun");
    private static final ResourceLocation AMMO = KuvaIds.of("tacz", "ammo");
    private static final String[] AMMO_IDS = {"kuvalich:kuva_zarr_charge", "kuvalich:kuva_nukor_cell"};
    private static BooleanSupplier packReady = () -> false;

    private KuvaArmory() {}

    public static void bind(BooleanSupplier check) {
        packReady = check;
    }

    public static int size() {
        return GHOULSAW + 1;
    }

    public static boolean ranged(int index) {
        return KuvaGun.byIndex(index) != null;
    }

    public static boolean gunsEnabled() {
        return packReady.getAsBoolean() && BuiltInRegistries.ITEM.containsKey(GUN);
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

    // 旧存档中带枪的玄骸在关包后仍能完成。只在读取时退回近战，不重写其身份。
    public static int available(int index) {
        if (!ranged(index) || gunsEnabled()) return index;
        return KuvaLichItems.KUVA_WEAPONS.indexOf(index == ZARR
                ? KuvaLichItems.KUVA_SHILDEG.get() : KuvaLichItems.ARCA_TITRON.get());
    }

    public static String id(int index) {
        KuvaGun gun = KuvaGun.byIndex(index);
        if (gun != null) return gun.id;
        Item item = melee(index);
        return item == null ? "" : BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    public static Component name(int index) {
        if (ranged(index)) return Component.translatable("kuvalich.gun." + id(index) + ".name");
        Item item = melee(index);
        return item == null ? Component.empty() : item.getDescription();
    }

    // 匠魂拔刀会把枪换成自己的 ticex:blitz_gun，NBT 原样带着，只比物品编号认不出来。
    static boolean isGun(ItemStack stack) {
        return GUN.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())) || TaczGunEnhanceUtil.isTaczGun(stack);
    }

    public static int index(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        if (isGun(stack)) {
            KuvaGun gun = KuvaGun.of(stack);
            return gun == null ? -1 : gun.index;
        }
        if (stack.is(KuvaLichItems.KUVA_GHOULSAW.get())) return GHOULSAW;
        return KuvaLichItems.KUVA_WEAPONS.indexOf(stack.getItem());
    }

    public static ItemStack stack(int index) {
        index = available(index);
        if (!ranged(index)) {
            Item item = melee(index);
            return item == null ? ItemStack.EMPTY : new ItemStack(item);
        }
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(GUN));
        KuvaGun gun = KuvaGun.byIndex(index);
        KuvaItemData.update(stack, tag -> {
            tag.putString("GunId", "kuvalich:" + gun.id);
            tag.putString("GunFireMode", gun.mode);
            tag.putInt("GunCurrentAmmoCount", gun.capacity);
        });
        WeaponModuleHandler.setBaseAttribute(stack);
        return stack;
    }

    // TaCZ 自己的枪械栏按枪包 index 的 type 列出，枪包改用 kuva_* 类型后只在这里出现。弹药栏不分类型，由 Forge 壳移除。
    public static void creativeEntries(java.util.function.Consumer<ItemStack> output) {
        if (!gunsEnabled()) return;
        for (KuvaGun gun : KuvaGun.values()) output.accept(stack(gun.index));
        for (String id : AMMO_IDS) output.accept(ammo(id, 1));
    }

    private static ItemStack ammo(String id, int count) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(AMMO), count);
        KuvaItemData.update(stack, tag -> tag.putString("AmmoId", id));
        return stack;
    }

    // 在战利品倍率之后加入一组补给。处决会把最后的伤害来源改成玩家普攻。
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 2)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof AbstractKuva target) || !(target.level() instanceof ServerLevel level)
                || target.isDemo() || target instanceof KuvaMasterEntity lich && lich.isAlly()
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT) || !gunsEnabled()) return;
        boolean eligible = target.isMercyFinishing() ? target.wasDownedByGun() : KuvaShot.fromPlayer(event.getSource());
        if (!eligible) return;
        var random = target.getRandom();
        if (!(target instanceof KuvaMasterEntity) && random.nextInt(4) != 0) return;
        ItemStack supply = random.nextBoolean() ? ammo(AMMO_IDS[0], random.nextInt(5) + 4)
                : ammo(AMMO_IDS[1], random.nextInt(13) + 12);
        var drop = new ItemEntity(level, target.getX(), target.getY(), target.getZ(), supply);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    public static boolean ammoStack(ItemStack stack) {
        if (stack.isEmpty() || !AMMO.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return false;
        String id = KuvaItemData.getString(stack, "AmmoId", "");
        for (String own : AMMO_IDS) if (own.equals(id)) return true;
        return false;
    }

    // 旧枪可能已有元素、等级或洗好的面板。再次初始化面板会触发重洗。
    public static boolean completeElement(ItemStack stack, long seed, int minimum, int maximum) {
        if (KuvaGun.of(stack) == null) return false;
        boolean base = !WeaponModuleHandler.hasBase(stack);
        if (base) WeaponModuleHandler.setBaseAttribute(stack);
        boolean type = KuvaWeaponUtil.getType(stack).isBlank();
        boolean level = KuvaWeaponUtil.getNumber(stack) <= 0;
        if (type) KuvaWeaponUtil.setType(stack, LichProfile.weaponElement(seed));
        if (level) KuvaWeaponUtil.setNumber(stack, Math.max(1, LichProfile.weaponLevel(seed, minimum, maximum)));
        return base || type || level;
    }

    public static ItemStack reward(int index, String element, int level) {
        int resolved = available(index);
        if (!ranged(resolved)) {
            Item item = melee(resolved);
            return item == null ? ItemStack.EMPTY : KuvaWeaponUtil.getItem(item, element, level);
        }
        ItemStack gun = stack(resolved);
        KuvaWeaponUtil.setType(gun, element);
        KuvaWeaponUtil.setNumber(gun, level);
        return gun;
    }
}
