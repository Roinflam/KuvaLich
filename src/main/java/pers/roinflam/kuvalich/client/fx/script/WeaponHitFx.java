package pers.roinflam.kuvalich.client.fx.script;

import pers.roinflam.kuvalich.mc112.render.Camera;
import net.minecraft.client.Minecraft;
import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.item.weapon.KuvaGhoulsaw;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;

/** 普通命中只报告材质音，元素和暴击仍由各自的事件处理。 */
final class WeaponHitFx {
    private static final Random RANDOM = new Random();
    private static final long[] PAIRS = new long[32];
    private static final long[] UNTIL = new long[PAIRS.length];
    private static int cursor;
    private static int count;

    private WeaponHitFx() {
    }

    static void beginTick() {
        count = 0;
    }

    private static boolean allow(HitBus.Hit h, boolean local) {
        // 双方 ID 组成的短队列不持有实体或世界。给本地玩家留两个名额。
        if (count >= (local ? 6 : 4)) {
            return false;
        }
        long key = ((long) h.attackerId << 32) | (h.victimId & 0xFFFFFFFFL);
        long now = KuvaFxDirector.clockMs();
        for (int i = 0; i < PAIRS.length; i++) {
            if (PAIRS[i] == key && now < UNTIL[i]) {
                return false;
            }
        }
        PAIRS[cursor] = key;
        UNTIL[cursor] = now + (local ? 80 : 120);
        cursor = (cursor + 1) % PAIRS.length;
        count++;
        return true;
    }

    static void play(HitBus.Hit h, boolean local) {
        if (!local && !h.sound) return;
        Minecraft mc = Minecraft.getMinecraft();
        Camera camera = KuvaFxDirector.camera();
        WeaponTrait trait = WeaponTrait.byId(h.variant);
        if (mc.world == null || camera == null || trait == null) {
            return;
        }
        Entity target = mc.world.getEntityByID(h.victimId);
        Entity attacker = mc.world.getEntityByID(h.attackerId);
        boolean saw = attacker instanceof EntityLivingBase living && living.getHeldItemMainhand().getItem() instanceof KuvaGhoulsaw;
        var voice = KuvaLichSounds.melee(trait, saw);
        int stage = local && attacker instanceof EntityLivingBase living
                && WeaponTrait.of(living.getHeldItemMainhand().getItem()) == trait
                ? FirstPersonMelee.soundStage(living, h.victimId) : 0;
        // 本人的咬合或落刃声要和手里的动作同步，有元素或暴击主音时只留一层轻响。
        if (!h.sound && stage == 0) return;
        Vec3d p = CombatFx.hitPoint(target, attacker, h.packet.pos());
        double dist = camera.getPosition().distanceTo(p);
        if (dist < 0.38D || dist > KuvaFxDirector.LOD_CORE_DIST || !allow(h, local)) {
            return;
        }
        boolean full = (h.packet.a & WeaponTrait.FULL) != 0;
        boolean passive = (h.packet.a & WeaponTrait.SPECIAL) != 0;
        if ((local || full && dist < 12.0D)
                && KuvaSoundPlayer.gate(local ? "kuva.strike.local" : "kuva.strike.near", local ? 100 : 160)) {
            int take = stage > 0 ? stage : passive ? 3 : 1 + RANDOM.nextInt(2);
            float volume = !local ? .84F : !h.sound ? 1.08F : full ? 1.32F : 1.14F;
            if (local && stage > 1) volume *= stage == 3 ? 1.09F : 1.045F;
            CombatFx.playCombat(voice.hit().get(), p, dist, local, volume, 1, FxTier.C, voice.offset() + take);
        }
    }
}
