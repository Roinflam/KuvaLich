package pers.roinflam.kuvalich.nemesis;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.utils.KuvaItemData;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** 档案编号一旦写入存档就不再调整。切模式只改变读数，不覆盖已经洗出的词条。 */
public enum KuvaGun {
    ZARR(13, 5, "SEMI", new Stats(.25, 2.5, .31), Map.of("BURST", new Stats(.37, 2.5, .097))),
    NUKOR(14, 77, "AUTO", new Stats(.07, 5, .50)),
    BRAMMA(15, 1, "SEMI", new Stats(.35, 2.1, .21)),
    CHAKKHURR(16, 11, "SEMI", new Stats(.5, 2.3, .27)),
    DRAKGOON(17, 11, "SEMI", new Stats(.19, 2.1, .09),
            Map.of("BURST", new Stats(.21, 2.5, .09))),
    HEK(18, 4, "SEMI", new Stats(.23, 2.1, .13286),
            Map.of("BURST", new Stats(.23, 2.1, .0332))),
    HIND(19, 90, "BURST", new Stats(.25, 2.1, .33),
            Map.of("SEMI", new Stats(.37, 2.9, .21), "AUTO", new Stats(.21, 1.9, .33))),
    KARAK(20, 70, "AUTO", new Stats(.23, 2.1, .31)),
    KOHM(21, 209, "AUTO", new Stats(.19, 2.3, .075)),
    OGRIS(22, 3, "SEMI", new Stats(.09, 2, .47)),
    QUARTAKK(23, 88, "AUTO", new Stats(.21, 1.9, .33),
            Map.of("BURST", new Stats(.31, 2.3, .27))),
    SOBEK(24, 20, "AUTO", new Stats(.21, 2.3, .21)),
    TONKOR(25, 1, "SEMI", new Stats(.3, 2.5, .17)),
    BRAKK(26, 11, "SEMI", new Stats(.29, 2, .111)),
    KRAKEN(27, 21, "BURST", new Stats(.21, 2.3, .29)),
    SEER(28, 9, "SEMI", new Stats(.21, 1.9, .33)),
    TWIN_STUBBAS(29, 114, "AUTO", new Stats(.23, 1.9, .31)),
    AYANGA(30, 33, "AUTO", new Stats(.35, 2, .2)),
    GRATTLER(31, 60, "AUTO", new Stats(.27, 2.1, .27));

    public record Stats(double critical, double multiplier, double status) {
        double value(String key) {
            return switch (key) {
                case "damage" -> 1;
                case "criticalStrikeProbability" -> critical;
                case "criticalStrikeMultiplier" -> multiplier;
                case "triggerChance" -> status;
                default -> 0;
            };
        }

        public void apply(CompoundTag tag) {
            tag.putDouble("damage", 1);
            tag.putDouble("criticalStrikeProbability", critical);
            tag.putDouble("criticalStrikeMultiplier", multiplier);
            tag.putDouble("triggerChance", status);
        }
    }

    public final int index;
    public final int capacity;
    public final String mode;
    public final String id;
    public final Stats base;
    private final Map<String, Stats> modes;
    private static final Map<String, KuvaGun> IDS = new HashMap<>();
    private static final Map<Integer, KuvaGun> BY_INDEX = new HashMap<>();

    static {
        for (KuvaGun gun : values()) {
            IDS.put("kuvalich:" + gun.id, gun);
            BY_INDEX.put(gun.index, gun);
        }
    }

    KuvaGun(int index, int capacity, String mode, Stats base) {
        this(index, capacity, mode, base, Map.of());
    }

    KuvaGun(int index, int capacity, String mode, Stats base, Map<String, Stats> modes) {
        this.index = index;
        this.capacity = capacity;
        this.mode = mode;
        this.base = base;
        this.modes = modes;
        this.id = "kuva_" + name().toLowerCase(Locale.ROOT);
    }

    public static KuvaGun byIndex(int index) {
        return BY_INDEX.get(index);
    }

    public static KuvaGun of(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !KuvaItemData.has(stack, "GunId")) return null;
        var gun = IDS.get(KuvaItemData.getString(stack, "GunId", ""));
        return gun != null && KuvaArmory.isGun(stack) ? gun : null;
    }

    public boolean clusters() {
        return this == ZARR || this == BRAMMA;
    }

    /** 点射档一扣扳机同时打出几份弹丸：海克四管齐射、夸塔克开镜四发。 */
    public int volley(ItemStack stack) {
        return (this == HEK || this == QUARTAKK) && "BURST".equals(KuvaItemData.getString(stack, "GunFireMode", mode)) ? 4 : 1;
    }

    public boolean explosive(ItemStack stack) {
        return switch (this) {
            case ZARR -> !"BURST".equals(KuvaItemData.getString(stack, "GunFireMode", mode));
            case BRAMMA, CHAKKHURR, OGRIS, TONKOR, SEER, AYANGA, GRATTLER -> true;
            default -> false;
        };
    }

    public double value(ItemStack stack, String key, double rolled) {
        double initial = base.value(key);
        if (initial == 0) return Double.isNaN(rolled) ? 0 : rolled;
        var current = modes.isEmpty() ? base : modes.getOrDefault(KuvaItemData.getString(stack, "GunFireMode", mode), base);
        if (Double.isNaN(rolled)) return current.value(key);
        return current == base ? rolled : rolled * current.value(key) / initial;
    }
}
