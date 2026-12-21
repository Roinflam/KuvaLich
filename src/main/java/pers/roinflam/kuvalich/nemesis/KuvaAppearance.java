package pers.roinflam.kuvalich.nemesis;

import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.UUID;

/** 只使用双方都知道的身份。种子取低 32 位，追击、感化和档案肖像共用同一套外观。 */
public enum KuvaAppearance {
    TROOPER("slave"),
    HEAVY("slave_heavy"),
    RAIDER("slave_raider"),
    PRISONER("larvling"),
    SCORPION("larvling_scorpion"),
    COMMANDER("master"),
    BASTION("master_bastion"),
    HUNTRESS("master_huntress"),
    MATRON("master_matron");

    public final String variant;
    public final ResourceLocation geometry;
    public final ResourceLocation texture;
    public final ResourceLocation glow;
    public final ResourceLocation fury;
    public final ResourceLocation animation;

    KuvaAppearance(String variant) {
        this.variant = variant;
        String name = "kuva_" + variant;
        geometry = KuvaIds.of(Reference.MOD_ID, "geo/" + name + ".geo.json");
        texture = KuvaIds.of(Reference.MOD_ID, "textures/entity/" + name + ".png");
        glow = KuvaIds.of(Reference.MOD_ID, "textures/entity/" + name + "_glowmask.png");
        fury = KuvaIds.of(Reference.MOD_ID, "textures/entity/" + name + "_furymask.png");
        animation = KuvaIds.of(Reference.MOD_ID, "animations/" + (variant.equals("master") ? "kuva" : name)
                + ".animation.json");
    }

    public static KuvaAppearance of(AbstractKuva mob) {
        if (mob instanceof KuvaMasterEntity lich) {
            return lich(identity(lich));
        }
        if (mob instanceof KuvaLarvlingEntity larvling) {
            return larvling.isScorpion() ? SCORPION : PRISONER;
        }
        return thrall(mob.getUniqueID());
    }

    public static int identity(KuvaMasterEntity lich) {
        int seed = lich.getLichSeed();
        if (seed != 0 || lich.isOwned() || lich.isAlly() || lich.getEntityId() < 0) return seed;
        // 命令演示和刷怪蛋没有绑定档案。
        String name = lich.getLichName();
        return name.isEmpty() ? lich.getUniqueID().hashCode() : name.hashCode();
    }

    private static int mix(int seed) {
        int v = (seed ^ (seed >>> 16)) * 0x7feb352d;
        v = (v ^ (v >>> 15)) * 0x846ca68b;
        return v ^ (v >>> 16);
    }

    public static KuvaAppearance lich(int seed) {
        boolean plated = (mix(seed) & 1) != 0;
        return LichPersona.of(seed) == LichPersona.LOGICAL
                ? (plated ? MATRON : HUNTRESS)
                : (plated ? BASTION : COMMANDER);
    }

    public static int ornaments(int seed) {
        return (mix(seed) >>> 1) & 3;
    }

    public boolean femaleVoice() {
        return this == HUNTRESS || this == MATRON || this == SCORPION;
    }

    public static KuvaAppearance thrall(UUID uuid) {
        return switch (Math.floorMod(mix(uuid.hashCode()), 3)) {
            case 0 -> HEAVY;
            case 1 -> RAIDER;
            default -> TROOPER;
        };
    }
}
