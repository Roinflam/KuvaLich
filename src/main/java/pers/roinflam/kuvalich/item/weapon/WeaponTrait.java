package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.platform.KuvaNet;

/** 编号用于命中特效，与玄骸生成武器的列表顺序无关。 */
public enum WeaponTrait {
    ARCA_TITRON(1, ArcaTitron.class),
    CAUSTACYST(2, Caustacyst.class),
    DESTREZA_PRIME(3, DestrezaPrime.class),
    GRAM_PRIME(4, GramPrime.class),
    GUANDAO_PRIME(5, GuandaoPrime.class),
    KUVA_SHILDEG(6, KuvaShildeg.class),
    MACHETE(7, Machete.class),
    PARACESIS(8, Paracesis.class),
    PENNANT(9, Pennant.class),
    PRISMA_VERITUX(10, PrismaVeritux.class),
    REAPER_PRIME(11, ReaperPrime.class),
    SANCTI_MAGISTAR(12, SanctiMagistar.class),
    VITRICA(13, Vitrica.class);

    private static final WeaponTrait[] ALL = values();
    public static final int HEAVY = 0x20;
    public static final int FULL = 0x100;
    public static final int SPECIAL = 0x200;
    public final int id;
    private final Class<? extends AbstractKuvaWeapon> type;

    WeaponTrait(int id, Class<? extends AbstractKuvaWeapon> type) {
        this.id = id;
        this.type = type;
    }

    @Nullable
    public static WeaponTrait byId(int id) {
        for (WeaponTrait trait : ALL) {
            if (trait.id == id) return trait;
        }
        return null;
    }

    @Nullable
    public static WeaponTrait of(Item item) {
        if (!(item instanceof AbstractKuvaWeapon)) return null;
        // 电锯借用既有挥击和下坠动作，不继承砍刀的战利品加成。
        if (item instanceof KuvaGhoulsaw) return MACHETE;
        for (WeaponTrait trait : ALL) {
            if (trait.type.isInstance(item)) return trait;
        }
        return null;
    }

    boolean ready(float strength) {
        return strength >= (this == DESTREZA_PRIME ? 0.66F : 0.90F);
    }

    /** 只筛敌我和受击资格，视线按每种效果的实际起点另判。 */
    public static boolean canSpreadTo(EntityPlayer player, EntityLivingBase other) {
        return player.world == other.world && other.isEntityAlive() && !(other instanceof EntityPlayer p && p.isSpectator())
                && MeleeHit.enemy(player, other);
    }

    public boolean onHit(LivingDamageEvent.Pre event, EntityPlayer player, float strength) {
        if (MeleeHit.friendly(player, event.getEntity())) return false;
        boolean full = ready(strength);
        boolean special = full && strike(new MeleeHit(player, event.getEntity(), event));
        int flags = id | (full ? FULL : 0) | (special ? SPECIAL : 0);
        if (!KuvaNet.ready()) return false;
        KuvaFx.tracking(event.getEntity(), FxId.WEAPON_HIT, flags, player.getEntityId() + 1);
        return true;
    }

    private boolean strike(MeleeHit hit) {
        return switch (this) {
            case ARCA_TITRON -> ArcaTitron.strike(hit);
            case CAUSTACYST -> Caustacyst.strike(hit);
            case DESTREZA_PRIME -> DestrezaPrime.strike(hit);
            case GRAM_PRIME -> GramPrime.strike(hit);
            case GUANDAO_PRIME -> GuandaoPrime.strike(hit);
            case KUVA_SHILDEG -> KuvaShildeg.strike(hit);
            case MACHETE -> hit.player().getHeldItemMainhand().getItem() instanceof KuvaGhoulsaw
                    ? KuvaGhoulsaw.strike(hit) : Machete.strike(hit);
            case PARACESIS -> Paracesis.strike(hit);
            case PENNANT -> Pennant.strike(hit);
            case PRISMA_VERITUX -> PrismaVeritux.strike(hit);
            case REAPER_PRIME -> ReaperPrime.strike(hit);
            case SANCTI_MAGISTAR -> SanctiMagistar.strike(hit);
            case VITRICA -> Vitrica.strike(hit);
        };
    }
}
