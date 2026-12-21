package pers.roinflam.kuvalich.compat.tacz;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaCluster;
import pers.roinflam.kuvalich.fx.ZarrPattern;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.fx.ServerFxQueue;
import pers.roinflam.kuvalich.mixin.tacz.EntityKineticBulletAccessor;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.module.weapon.KuvaShot;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** TaCZ 已结算主命中。分裂和连锁只产生有限的额外命中，不再生成新的弹体。 */
public final class KuvaEnergyEvents {
    private static final ResourceLocation ZARR = KuvaGunItems.ZARR;
    private static final ResourceLocation NUKOR = KuvaGunItems.NUKOR;
    private final Map<ServerPlayer, Beam> beams = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<ServerPlayer, Long> lastBarrage = Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent
    public void inventory(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var inventory = player.getInventory();
        int slot = inventory.selected;
        boolean scan = (player.tickCount + player.getId()) % 20 == 0;
        for (int i = scan ? 0 : slot; i < (scan ? inventory.getContainerSize() : slot + 1); i++) {
            var stack = inventory.getItem(i);
            if (!(stack.getItem() instanceof IGun) || KuvaGun.of(stack) == null) continue;
            if (WeaponModuleHandler.hasBase(stack) && !KuvaWeaponUtil.getType(stack).isBlank()
                    && KuvaWeaponUtil.getNumber(stack) > 0) continue;
            if (!KuvaArmory.gunsEnabled()) return;
            if (KuvaArmory.completeElement(stack, player.getRandom().nextLong(),
                    ModConfig.KUVA_LICH.baseMinimumLevel.get(), ModConfig.KUVA_LICH.baseMaximumLevel.get())) {
                inventory.setChanged();
            }
        }
    }

    // 按开火时间升温，空挥、转火和多重射击不会重置或重复累计。单位为游戏刻。
    public record Beam(long tick, float heat) {
        public static Beam fire(long now, Beam last) {
            if (last == null || now < last.tick) return new Beam(now, 0);
            long gap = now - last.tick;
            float heat = gap <= 4 ? Math.min(1, last.heat + gap / 12F)
                    : Math.max(0, last.heat - Math.max(0L, gap - 16) / 40F);
            return new Beam(now, heat);
        }

        float scale() {
            return 0.3F + 0.7F * heat;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFire(GunFireEvent event) {
        if (!(event.getShooter() instanceof ServerPlayer player)) return;
        var stack = event.getGunItemStack();
        if (stack.getItem() instanceof IGun gun && NUKOR.equals(gun.getGunId(stack))) {
            beams.compute(player, (p, last) -> Beam.fire(p.level().getGameTime(), last));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onBeam(EntityHurtByGunEvent.Pre event) {
        if (NUKOR.equals(event.getGunId()) && event.getAttacker() instanceof ServerPlayer player) {
            Beam state = beams.get(player);
            if (state != null) event.setBaseAmount(event.getBaseAmount() * state.scale());
        }
    }

    private void beam(ServerLevel level, Vec3 point, ServerPlayer player, LivingEntity target) {
        Beam state = beams.get(player);
        int heat = state == null ? 0 : Math.round(state.heat * 12);
        KuvaFx.near(level, point, 48, FxId.KUVA_ENERGY, target, 2 | (heat << 2), player.getId() + 1);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void ricochet(AmmoHitBlockEvent event) {
        EntityKineticBullet bullet = event.getAmmo();
        if (bullet.level().isClientSide() || !KuvaGunItems.DRAKGOON.equals(bullet.getGunId())
                || !bullet.addTag(KuvaRicochet.TAG)) {
            return;
        }
        // 取消后 TaCZ 不销毁弹体，本刻随后按改过的速度继续飞
        Vec3 normal = Vec3.atLowerCornerOf(event.getHitResult().getDirection().getNormal());
        bullet.setPos(KuvaRicochet.position(event.getHitResult().getLocation(), normal));
        bullet.setDeltaMovement(KuvaRicochet.velocity(bullet.getDeltaMovement(), normal));
        bullet.hasImpulse = true;
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlock(AmmoHitBlockEvent event) {
        EntityKineticBullet bullet = event.getAmmo();
        if (!(bullet.level() instanceof ServerLevel level) || !(bullet.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        Vec3 point = event.getHitResult().getLocation();
        if (NUKOR.equals(bullet.getGunId())) {
            beam(level, point, player, null);
        } else if (ZARR.equals(bullet.getGunId()) && !cannon(bullet)) {
            Vec3 normal = Vec3.atLowerCornerOf(event.getHitResult().getDirection().getNormal());
            barrage(level, point.add(normal.scale(0.035)), player);
        }
    }

    @SubscribeEvent
    public void onDetonate(ExplosionEvent.Detonate event) {
        KuvaBlastGuard.clear();
        if (event.getLevel() instanceof ServerLevel level
                && event.getExplosion().getDirectSourceEntity() instanceof EntityKineticBullet bullet
                && bullet.getOwner() instanceof ServerPlayer player && player.level() == level) {
            var weapon = KuvaShot.weapon(bullet);
            KuvaGun kind = KuvaGun.of(weapon);
            if (kind == null) return;
            var properties = (EntityKineticBulletAccessor) bullet;
            KuvaBlastGuard.arm(player, kind, properties.kuvalich$blastDamage(), properties.kuvalich$radius());
            if (!kind.explosive(weapon)) return;
            // 使用 TaCZ 最终确认的爆心。实体、方块和空中引爆只走这一个入口，取消的爆炸不再分裂。
            Vec3 point = event.getExplosion().center();
            float radius = properties.kuvalich$radius();
            if (radius > 0 && Float.isFinite(radius)) {
                if (kind == KuvaGun.ZARR) ZarrShell.excludeSiblings(bullet, event.getAffectedEntities());
                if (kind.clusters()) {
                    split(level, point, player, KuvaCluster.childDamage(properties.kuvalich$blastDamage()), radius, bullet);
                } else {
                    // 不分裂的主爆沿用同一套距离和遮挡预算，三条轨迹的长度均为零。
                    int pattern = KuvaCluster.withRadius(0, radius);
                    KuvaFx.near(level, point, 48, FxId.KUVA_ENERGY, null, KuvaCluster.effect(pattern, radius), pattern);
                }
            }
        }
    }

    private void barrage(ServerLevel level, Vec3 point, ServerPlayer player) {
        // 同一簇散射只标一次落点，避免每颗弹丸各发一包。
        long now = level.getGameTime();
        Long last = lastBarrage.get(player);
        if (last != null && now >= last && now - last < 4) return;
        lastBarrage.put(player, now);
        KuvaFx.near(level, point, 36, FxId.KUVA_ENERGY, null, 4, player.getId() + 1);
    }

    @SubscribeEvent
    public void onHit(EntityHurtByGunEvent.Post event) {
        if (event.getHurtEntity() instanceof LivingEntity target) {
            impact(event.getBullet(), target, event.getAttacker(), event.getBaseAmount());
        }
    }

    @SubscribeEvent
    public void onKill(EntityKillByGunEvent event) {
        impact(event.getBullet(), event.getKilledEntity(), event.getAttacker(), event.getBaseDamage());
    }

    private static boolean cannon(EntityKineticBullet bullet) {
        return ZARR.equals(bullet.getGunId()) && ((EntityKineticBulletAccessor) bullet).kuvalich$isExplosive();
    }

    private void impact(Entity source, LivingEntity target, LivingEntity shooter, float damage) {
        if (!(source instanceof EntityKineticBullet bullet) || !(shooter instanceof ServerPlayer player)
                || !(target.level() instanceof ServerLevel level) || player.level() != level) {
            return;
        }
        Vec3 point = target.getBoundingBox().getCenter();
        if (ZARR.equals(bullet.getGunId()) && !cannon(bullet)) {
            barrage(level, point, player);
        } else if (NUKOR.equals(bullet.getGunId())) {
            beam(level, point, player, target);
            spread(level, point, player, target, 9, 2, damage * 0.5F, bullet);
        }
    }

    static void split(ServerLevel level, Vec3 center, ServerPlayer player, float damage) {
        split(level, center, player, damage, KuvaCluster.MAIN_RADIUS, null);
    }

    static void split(ServerLevel level, Vec3 center, ServerPlayer player, float damage, float mainRadius, Entity bullet) {
        boolean bow = bullet instanceof EntityKineticBullet b && KuvaGunItems.BRAMMA.equals(b.getGunId());
        float radius = KuvaCluster.childRadius(mainRadius, bow);
        Vec3 toward = player.getEyePosition().subtract(center).normalize();
        BlockHitResult face = trace(level, center.add(toward.scale(0.32)), center.subtract(toward.scale(0.18)), player);
        boolean wall = face.getType() == HitResult.Type.BLOCK && face.getDirection().getAxis().isHorizontal();
        Vec3 outward = wall ? Vec3.atLowerCornerOf(face.getDirection().getNormal()) : toward;
        int seed = level.random.nextInt(256);
        int pattern = KuvaCluster.withRadius(seed, mainRadius);
        if (wall) pattern = KuvaCluster.wallFan(pattern, outward);
        ZarrShell.Salvo salvo = bullet instanceof ZarrShell shell ? shell.kuvalich$salvo() : null;
        ZarrPattern fan = salvo == null ? ZarrPattern.start(mainRadius, seed, 0, 1, wall ? outward : null)
                : ZarrPattern.start(mainRadius, salvo.id().hashCode(), salvo.index(), salvo.count(), wall ? outward : null);
        Vec3 start = (wall ? face.getLocation() : center).add(outward.scale(0.035));
        for (int i = 0; i < KuvaCluster.COUNT; i++) {
            Vec3 delta = bow ? KuvaCluster.offset(pattern, i, mainRadius) : fan.offset(i);
            Vec3 goal = center.add(delta);
            if (!level.hasChunkAt(BlockPos.containing(goal))) continue;
            HitResult hit = trace(level, start, goal, player);
            double reach = hit.getType() == HitResult.Type.MISS ? 1 : hit.getLocation().distanceTo(center) / delta.length() * 0.94;
            Vec3 point;
            if (bow) {
                pattern = KuvaCluster.withReach(pattern, i, reach);
                point = KuvaCluster.destination(center, pattern, i, mainRadius);
            } else {
                fan = fan.withReach(i, reach);
                Vec3 top = fan.destination(center, i);
                if (!level.hasChunkAt(BlockPos.containing(top))) continue;
                BlockHitResult ground = trace(level, top, top.add(0, -7.5, 0), player);
                if (ground.getType() == HitResult.Type.BLOCK) {
                    ZarrPattern landed = fan.withFloor(i, center.y, ground.getLocation().y);
                    if (trace(level, start, landed.destination(center, i), player).getType() == HitResult.Type.MISS) {
                        fan = landed;
                    }
                }
                point = fan.destination(center, i);
            }
            // 爆炸在实体刻内发生，延时队列当刻末尾就会推进一次。
            ServerFxQueue.schedule(bow ? KuvaCluster.delay(i) : fan.ticks(i) + 1, null, () -> {
                if (!player.isAlive() || player.isRemoved() || player.level() != level || !level.getServer().isRunning()
                        || !level.hasChunkAt(BlockPos.containing(point)) || !level.hasChunkAt(BlockPos.containing(center))) {
                    return;
                }
                HitResult check = trace(level, start, point, player);
                Vec3 origin = check.getType() == HitResult.Type.MISS ? point : check.getLocation().lerp(start, 0.06);
                KuvaFx.near(level, origin, 48, FxId.KUVA_ENERGY, bow ? null : bullet, 1, Math.round(radius * 100));
                spread(level, origin, player, null, radius, 4, damage, bullet);
            });
        }
        if (bow) {
            KuvaFx.near(level, center, 48, FxId.KUVA_ENERGY, null, KuvaCluster.effect(pattern, mainRadius), pattern);
        } else {
            KuvaFx.near(level, center, 48, FxId.ZARR_SPLIT, bullet, fan.ground(), fan.fan());
        }
    }

    static void spread(ServerLevel level, Vec3 origin, ServerPlayer player, LivingEntity primary,
                       double radius, int remaining, float damage) {
        spread(level, origin, player, primary, radius, remaining, damage, null);
    }

    static void spread(ServerLevel level, Vec3 origin, ServerPlayer player, LivingEntity primary,
                       double radius, int remaining, float damage, Entity bullet) {
        if (!(damage > 0) || !Float.isFinite(damage)) {
            return;
        }
        List<LivingEntity> targets = new ArrayList<>();
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class), new AABB(origin, origin).inflate(radius),
                e -> e != primary && WeaponTrait.canSpreadTo(player, e)
                        && e.getBoundingBox().getCenter().distanceToSqr(origin) <= radius * radius, targets, 32);
        targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
        int checked = 0;
        for (LivingEntity next : targets) {
            if (++checked > 16 || remaining == 0) {
                break;
            }
            Vec3 end = next.getBoundingBox().getCenter();
            if (trace(level, origin, end, player).getType() != HitResult.Type.MISS) {
                continue;
            }
            KuvaShot.Hit source = KuvaShot.weapon(bullet).isEmpty() ? null : new KuvaShot.Hit(primary == null
                    ? player.damageSources().explosion(bullet, player)
                    : player.damageSources().mobProjectile(bullet, player), true);
            if (primary != null) {
                // 固定最近的两个可见目标，不让光束闪断或跳到第三个目标。
                KuvaFx.near(level, end, 48, FxId.KUVA_ENERGY, next, 3, primary.getId() + 1);
                WeaponCombatHandler.secondaryHit(player, primary, next, damage, source);
                remaining--;
            } else if (WeaponCombatHandler.secondaryHit(player, null, next, damage, source)) {
                next.knockback(0.22, origin.x - next.getX(), origin.z - next.getZ());
                remaining--;
            }
        }
    }

    private static BlockHitResult trace(ServerLevel level, Vec3 start, Vec3 end, ServerPlayer player) {
        return level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }
}
