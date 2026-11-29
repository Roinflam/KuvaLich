package pers.roinflam.kuvalich.forge.forward;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.TriState;
import pers.roinflam.kuvalich.bus.WeakEventRef;
import pers.roinflam.kuvalich.bus.event.ArrowLooseEvent;
import pers.roinflam.kuvalich.bus.event.AttackEntityEvent;
import pers.roinflam.kuvalich.bus.event.BlockEvent;
import pers.roinflam.kuvalich.bus.event.BlockExperienceEvent;
import pers.roinflam.kuvalich.bus.event.CriticalHitEvent;
import pers.roinflam.kuvalich.bus.event.EntityJoinLevelEvent;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.bus.event.ItemEntityPickupEvent;
import pers.roinflam.kuvalich.bus.event.ItemTossEvent;
import pers.roinflam.kuvalich.bus.event.LivingChangeTargetEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.bus.event.LivingEntityUseItemEvent;
import pers.roinflam.kuvalich.bus.event.LivingEvent;
import pers.roinflam.kuvalich.bus.event.LivingHealEvent;
import pers.roinflam.kuvalich.bus.event.MobSpawnEvent;
import pers.roinflam.kuvalich.bus.event.PlayerContainerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerInteractEvent;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppedEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;

import static pers.roinflam.kuvalich.forge.forward.Forwarders.forward;

/**
 * 逻辑事件（两端都可能发）的转发登记和直通包装。
 * <p>
 * 有可写成员或可取消的事件用下面的包装子类：构造时把当时的值交给父类，之后可写的成员和取消状态全部覆写成读写 NeoForge 事件本身，
 * 本模组和别的模组互相看得见改值和取消。只弱引用 NeoForge 事件（{@link WeakEventRef}），分发结束后不能再读写。
 * 只读、不可取消的事件（登入登出、tick 等）成员在 NeoForge 那边也是定死的，直接按当时的值建本模组的事件类，不另写包装。
 * 两种都是每个 NeoForge 事件对象新建一个，不复用。
 * </p>
 * <p>
 * 这里不转的：伤害三段由 mixin 在 1.20.1 的原位置发（{@code forge/damage/DamageStages}），
 * 生物 tick 由 common 的 {@code MixinLivingEntityTick} 发，换身由 common 的 {@code restoreFrom} 注入发。
 * NeoForge 的 EntityTickEvent、PlayerEvent.Clone 位置或语义都变了，转进来就和自己发的那份重复。
 * </p>
 */
final class LogicForwards {

    private LogicForwards() {
    }

    static void register() {
        // 伤害链里平台事件位置没变的几种
        forward(net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class, LivingDeathEvent.class, Death.class, Death::new);
        forward(net.neoforged.neoforge.event.entity.living.LivingDropsEvent.class, LivingDropsEvent.class, Drops.class, Drops::new);
        forward(net.neoforged.neoforge.event.entity.living.LivingHealEvent.class, LivingHealEvent.class, Heal.class, Heal::new);
        forward(net.neoforged.neoforge.event.entity.player.AttackEntityEvent.class,
                AttackEntityEvent.class, AttackEntity.class, AttackEntity::new);
        forward(net.neoforged.neoforge.event.entity.player.CriticalHitEvent.class,
                CriticalHitEvent.class, CriticalHit.class, CriticalHit::new);

        // 生物
        forward(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent.class,
                LivingEvent.LivingJumpEvent.class, e -> new LivingEvent.LivingJumpEvent(e.getEntity()));
        forward(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent.class,
                LivingChangeTargetEvent.class, ChangeTarget.class, ChangeTarget::new);
        forward(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start.class,
                LivingEntityUseItemEvent.Start.class, UseItemStart.class, UseItemStart::new);
        forward(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick.class,
                LivingEntityUseItemEvent.Tick.class, UseItemTick.class, UseItemTick::new);
        forward(net.neoforged.neoforge.event.entity.player.ArrowLooseEvent.class,
                ArrowLooseEvent.class, ArrowLoose.class, ArrowLoose::new);
        forward(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.class,
                MobSpawnEvent.PositionCheck.class, PositionCheck.class, PositionCheck::new);

        // 实体进出世界、换维度
        forward(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,
                EntityJoinLevelEvent.class, JoinLevel.class, JoinLevel::new);
        forward(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class,
                EntityLeaveLevelEvent.class, e -> new EntityLeaveLevelEvent(e.getEntity(), e.getLevel()));
        forward(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent.class,
                EntityTravelToDimensionEvent.class, TravelToDimension.class, TravelToDimension::new);

        // 玩家生命周期
        forward(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent.class,
                PlayerEvent.PlayerLoggedInEvent.class, e -> new PlayerEvent.PlayerLoggedInEvent(e.getEntity()));
        forward(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.class,
                PlayerEvent.PlayerLoggedOutEvent.class, e -> new PlayerEvent.PlayerLoggedOutEvent(e.getEntity()));
        forward(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent.class,
                PlayerEvent.PlayerRespawnEvent.class,
                e -> new PlayerEvent.PlayerRespawnEvent(e.getEntity(), e.isEndConquered()));
        forward(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent.class,
                PlayerEvent.PlayerChangedDimensionEvent.class,
                e -> new PlayerEvent.PlayerChangedDimensionEvent(e.getEntity(), e.getFrom(), e.getTo()));
        forward(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking.class,
                PlayerEvent.StartTracking.class, e -> new PlayerEvent.StartTracking(e.getEntity(), e.getTarget()));

        // 玩家操作
        forward(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed.class,
                PlayerEvent.BreakSpeed.class, BreakSpeed.class, BreakSpeed::new);
        forward(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent.class,
                BlockEvent.BreakEvent.class, BlockBreak.class, BlockBreak::new);
        forward(net.neoforged.neoforge.event.level.BlockDropsEvent.class,
                BlockExperienceEvent.class, BlockExperience.class, BlockExperience::new);
        // 1.20.1 拾取延迟没到时不发；NeoForge 每次碰到都发，延迟期间的滤掉
        forward(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre.class,
                ItemEntityPickupEvent.Pre.class, PickupPre.class, PickupPre::new,
                e -> !e.getItemEntity().hasPickUpDelay());
        forward(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post.class,
                ItemEntityPickupEvent.Post.class, LogicForwards::pickupPost);
        forward(net.neoforged.neoforge.event.entity.item.ItemTossEvent.class, ItemTossEvent.class, ItemToss.class, ItemToss::new);
        forward(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open.class,
                PlayerContainerEvent.Open.class, e -> new PlayerContainerEvent.Open(e.getEntity(), e.getContainer()));
        forward(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific.class,
                PlayerInteractEvent.EntityInteractSpecific.class, InteractSpecific.class, InteractSpecific::new);
        forward(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract.class,
                PlayerInteractEvent.EntityInteract.class, InteractEntity.class, InteractEntity::new);
        forward(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class,
                PlayerInteractEvent.RightClickBlock.class, RightClickBlock.class, RightClickBlock::new);
        forward(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem.class,
                PlayerInteractEvent.RightClickItem.class, RightClickItem.class, RightClickItem::new);
        forward(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.class,
                PlayerInteractEvent.LeftClickBlock.class, LeftClickBlock.class, LeftClickBlock::new);

        // tick 和服务器生命周期
        forward(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre.class,
                PlayerTickEvent.Pre.class, e -> new PlayerTickEvent.Pre(e.getEntity()));
        forward(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post.class,
                PlayerTickEvent.Post.class, e -> new PlayerTickEvent.Post(e.getEntity()));
        forward(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre.class,
                ServerTickEvent.Pre.class, LogicForwards::serverTickPre);
        forward(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,
                ServerTickEvent.Post.class, LogicForwards::serverTickPost);
        forward(net.neoforged.neoforge.event.server.ServerStoppingEvent.class,
                ServerStoppingEvent.class, e -> new ServerStoppingEvent(e.getServer()));
        forward(net.neoforged.neoforge.event.server.ServerStoppedEvent.class,
                ServerStoppedEvent.class, e -> new ServerStoppedEvent(e.getServer()));
        forward(net.neoforged.neoforge.event.RegisterCommandsEvent.class, RegisterCommandsEvent.class,
                e -> new RegisterCommandsEvent(e.getDispatcher(), e.getCommandSelection(), e.getBuildContext()));
    }

    // hasTime 每次读都要现问 NeoForge 事件；只经弱引用拿，免得包装对象拴住 NeoForge 事件
    private static ServerTickEvent.Pre serverTickPre(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) {
        WeakEventRef<net.neoforged.neoforge.event.tick.ServerTickEvent.Pre> ref = new WeakEventRef<>(e);
        return new ServerTickEvent.Pre(() -> ref.get().hasTime(), e.getServer());
    }

    private static ServerTickEvent.Post serverTickPost(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
        WeakEventRef<net.neoforged.neoforge.event.tick.ServerTickEvent.Post> ref = new WeakEventRef<>(e);
        return new ServerTickEvent.Post(() -> ref.get().hasTime(), e.getServer());
    }

    // 1.20.1 给的是这次捡到的那份；NeoForge 只有捡之前的复制和地上剩的，相减得出
    private static ItemEntityPickupEvent.Post pickupPost(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post e) {
        ItemStack original = e.getOriginalStack();
        ItemStack picked = original.copyWithCount(Math.max(0, original.getCount() - e.getCurrentStack().getCount()));
        return new ItemEntityPickupEvent.Post(e.getPlayer(), e.getItemEntity(), picked);
    }

    static final class Death extends LivingDeathEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> e;

        Death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
            super(e.getEntity(), e.getSource());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class Drops extends LivingDropsEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.LivingDropsEvent> e;

        Drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) {
            // 1.21.1 没有掠夺等级了，本模组也没人读它
            super(e.getEntity(), e.getSource(), e.getDrops(), 0, e.isRecentlyHit());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class Heal extends LivingHealEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.LivingHealEvent> e;

        Heal(net.neoforged.neoforge.event.entity.living.LivingHealEvent e) {
            super(e.getEntity(), e.getAmount());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public float getAmount() {
            return e.get().getAmount();
        }

        @Override
        public void setAmount(float amount) {
            e.get().setAmount(amount);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class AttackEntity extends AttackEntityEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.AttackEntityEvent> e;

        AttackEntity(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
            super(e.getEntity(), e.getTarget());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class CriticalHit extends CriticalHitEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.CriticalHitEvent> e;

        CriticalHit(net.neoforged.neoforge.event.entity.player.CriticalHitEvent e) {
            super(e.getEntity(), e.getTarget(), e.getVanillaMultiplier(), e.isVanillaCritical());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public float getDamageModifier() {
            return e.get().getDamageMultiplier();
        }

        // NeoForge 设负数倍率直接抛异常，别让一个监听把整次攻击打断
        @Override
        public void setDamageModifier(float damageModifier) {
            e.get().setDamageMultiplier(Math.max(0.0F, damageModifier));
        }
    }

    // ==================== 生物 ====================

    static final class ChangeTarget extends LivingChangeTargetEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent> e;

        ChangeTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
            super(e.getEntity(), e.getOriginalAboutToBeSetTarget());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public LivingEntity getNewTarget() {
            return e.get().getNewAboutToBeSetTarget();
        }

        @Override
        public void setNewTarget(LivingEntity newTarget) {
            e.get().setNewAboutToBeSetTarget(newTarget);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class UseItemStart extends LivingEntityUseItemEvent.Start {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start> e;

        UseItemStart(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start e) {
            super(e.getEntity(), e.getItem(), e.getDuration());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getDuration() {
            return e.get().getDuration();
        }

        @Override
        public void setDuration(int duration) {
            e.get().setDuration(duration);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class UseItemTick extends LivingEntityUseItemEvent.Tick {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick> e;

        UseItemTick(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick e) {
            super(e.getEntity(), e.getItem(), e.getDuration());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getDuration() {
            return e.get().getDuration();
        }

        @Override
        public void setDuration(int duration) {
            e.get().setDuration(duration);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class ArrowLoose extends ArrowLooseEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.ArrowLooseEvent> e;

        ArrowLoose(net.neoforged.neoforge.event.entity.player.ArrowLooseEvent e) {
            super(e.getEntity(), e.getBow(), e.getLevel(), e.getCharge(), e.hasAmmo());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getCharge() {
            return e.get().getCharge();
        }

        @Override
        public void setCharge(int charge) {
            e.get().setCharge(charge);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class PositionCheck extends MobSpawnEvent.PositionCheck {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck> e;

        PositionCheck(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck e) {
            super(e.getEntity(), e.getLevel(), e.getSpawnType(), e.getSpawner());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Result getResult() {
            return Result.valueOf(e.get().getResult().name());
        }

        @Override
        public void setResult(Result result) {
            e.get().setResult(
                    net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.valueOf(result.name()));
        }
    }

    // ==================== 实体进出世界、换维度 ====================

    static final class JoinLevel extends EntityJoinLevelEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> e;

        JoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
            super(e.getEntity(), e.getLevel(), e.loadedFromDisk());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class TravelToDimension extends EntityTravelToDimensionEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent> e;

        TravelToDimension(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent e) {
            super(e.getEntity(), e.getDimension());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    // ==================== 玩家操作 ====================

    static final class BreakSpeed extends PlayerEvent.BreakSpeed {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed> e;

        BreakSpeed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed e) {
            super(e.getEntity(), e.getState(), e.getOriginalSpeed(), e.getPosition().orElse(null));
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public float getNewSpeed() {
            return e.get().getNewSpeed();
        }

        @Override
        public void setNewSpeed(float newSpeed) {
            e.get().setNewSpeed(newSpeed);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class BlockBreak extends BlockEvent.BreakEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.level.BlockEvent.BreakEvent> e;

        // NeoForge 的 BreakEvent 只能用 Level 构造，getLevel() 声明成 LevelAccessor 而已
        BlockBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
            super((Level) e.getLevel(), e.getPos(), e.getState(), e.getPlayer());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class BlockExperience extends BlockExperienceEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.level.BlockDropsEvent> e;

        BlockExperience(net.neoforged.neoforge.event.level.BlockDropsEvent e) {
            super(e.getLevel(), e.getPos(), e.getState(), e.getBlockEntity(), e.getBreaker(), e.getTool(),
                    e.getDroppedExperience());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getDroppedExperience() {
            return e.get().getDroppedExperience();
        }

        // NeoForge 设负数直接抛异常；1.20.1 设负数也就是不掉经验
        @Override
        public void setDroppedExperience(int experience) {
            e.get().setDroppedExperience(Math.max(0, experience));
        }
    }

    // NeoForge 的 Pre 不可取消，改成拒绝拾取；撤销取消只撤本模组设的那种拒绝，强制拾取原样留着
    static final class PickupPre extends ItemEntityPickupEvent.Pre {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre> e;

        PickupPre(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre e) {
            super(e.getPlayer(), e.getItemEntity());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().canPickup().isFalse();
        }

        @Override
        public void setCanceled(boolean canceled) {
            net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre ev = e.get();
            if (canceled) {
                ev.setCanPickup(TriState.FALSE);
            } else if (ev.canPickup().isFalse()) {
                ev.setCanPickup(TriState.DEFAULT);
            }
        }
    }

    static final class ItemToss extends ItemTossEvent {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.item.ItemTossEvent> e;

        ItemToss(net.neoforged.neoforge.event.entity.item.ItemTossEvent e) {
            super(e.getEntity(), e.getPlayer());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class InteractSpecific extends PlayerInteractEvent.EntityInteractSpecific {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific> e;

        InteractSpecific(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific e) {
            super(e.getEntity(), e.getHand(), e.getTarget(), e.getLocalPos());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class InteractEntity extends PlayerInteractEvent.EntityInteract {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract> e;

        InteractEntity(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
            super(e.getEntity(), e.getHand(), e.getTarget());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class RightClickBlock extends PlayerInteractEvent.RightClickBlock {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock> e;

        RightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
            super(e.getEntity(), e.getHand(), e.getPos(), e.getHitVec());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class RightClickItem extends PlayerInteractEvent.RightClickItem {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem> e;

        RightClickItem(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
            super(e.getEntity(), e.getHand());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class LeftClickBlock extends PlayerInteractEvent.LeftClickBlock {
        private final WeakEventRef<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock> e;

        LeftClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
            super(e.getEntity(), e.getPos(), e.getFace());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }
}
