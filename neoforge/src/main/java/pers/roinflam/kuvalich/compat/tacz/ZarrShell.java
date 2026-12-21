package pers.roinflam.kuvalich.compat.tacz;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.UUID;

public interface ZarrShell {
    record Salvo(UUID id, int index, int count) {}

    Salvo kuvalich$salvo();

    default UUID kuvalich$volley() {
        return kuvalich$salvo() == null ? null : kuvalich$salvo().id();
    }

    void kuvalich$setVolley(Salvo salvo);

    static void excludeSiblings(EntityKineticBullet source, List<Entity> affected) {
        UUID volley = ((ZarrShell) source).kuvalich$volley();
        if (volley == null) return;
        // 首枚引爆时，同发的其余主炮可能还在上一刻的位置。
        affected.removeIf(e -> e != source && e instanceof EntityKineticBullet other
                && volley.equals(((ZarrShell) other).kuvalich$volley()) && other.getOwner() == source.getOwner());
    }
}
