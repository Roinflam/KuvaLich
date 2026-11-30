package pers.roinflam.kuvalich.forge.forward;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.WeakEventRef;
import pers.roinflam.kuvalich.bus.event.ArrowLooseEvent;
import pers.roinflam.kuvalich.bus.event.AttackEntityEvent;
import pers.roinflam.kuvalich.bus.event.BlockEvent;
import pers.roinflam.kuvalich.bus.event.CriticalHitEvent;
import pers.roinflam.kuvalich.bus.event.EntityJoinLevelEvent;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.bus.event.ItemEntityPickupEvent;
import pers.roinflam.kuvalich.bus.event.ItemTossEvent;
import pers.roinflam.kuvalich.bus.event.LivingChangeTargetEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.bus.event.LivingEntityUseItemEvent;
import pers.roinflam.kuvalich.bus.event.LivingEvent;
import pers.roinflam.kuvalich.bus.event.LivingHealEvent;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;
import pers.roinflam.kuvalich.bus.event.MobSpawnEvent;
import pers.roinflam.kuvalich.bus.event.PlayerContainerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerInteractEvent;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppedEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;
import pers.roinflam.kuvalich.mc112.entity.MobSpawnType;
import pers.roinflam.kuvalich.mc112.util.EntityLeaveTracker;
import pers.roinflam.kuvalich.mc112.util.ServerLifecycle;

import javax.annotation.Nullable;
import java.util.function.BooleanSupplier;

import static pers.roinflam.kuvalich.forge.forward.Forwarders.forward;
import static pers.roinflam.kuvalich.forge.forward.Forwarders.forwardTick;
import static pers.roinflam.kuvalich.forge.forward.Forwarders.target;

/**
 * 逻辑事件（两端都可能发）的转发登记和直通包装。
 * <p>
 * 有可写成员或可取消的事件用下面的包装子类：构造时把当时的值交给父类，之后可写的成员和取消状态全部覆写成读写 Forge 事件本身，
 * 本模组和别的模组互相看得见改值和取消。只弱引用 Forge 事件（{@link WeakEventRef}），分发结束后不能再读写。
 * 只读、不可取消的事件（登入登出、tick 等）成员在 Forge 那边也是定死的，直接按当时的值建本模组的事件类，不另写包装。
 * 两种都是每个 Forge 事件对象新建一个，不复用。
 * </p>
 */
final class LogicForwards {

    private LogicForwards() {
    }

    static void register() {
        // 伤害链
        forward(net.minecraftforge.event.entity.living.LivingAttackEvent.class,
                LivingIncomingDamageEvent.class, IncomingDamage.class, IncomingDamage::new);
        forward(net.minecraftforge.event.entity.living.LivingHurtEvent.class, LivingHurtEvent.class, Hurt.class, Hurt::new);
        forward(net.minecraftforge.event.entity.living.LivingDamageEvent.class,
                LivingDamageEvent.Pre.class, DamagePre.class, DamagePre::new);
        forward(net.minecraftforge.event.entity.living.LivingDeathEvent.class, LivingDeathEvent.class, Death.class, Death::new);
        forward(net.minecraftforge.event.entity.living.LivingDropsEvent.class, LivingDropsEvent.class, Drops.class, Drops::new);
        forward(net.minecraftforge.event.entity.living.LivingHealEvent.class, LivingHealEvent.class, Heal.class, Heal::new);
        forward(net.minecraftforge.event.entity.player.AttackEntityEvent.class,
                AttackEntityEvent.class, AttackEntity.class, AttackEntity::new);
        forward(net.minecraftforge.event.entity.player.CriticalHitEvent.class,
                CriticalHitEvent.class, CriticalHit.class, CriticalHit::new);

        // 生物
        forward(net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent.class,
                EntityTickEvent.Pre.class, LivingTick.class, LivingTick::new);
        forward(net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent.class,
                LivingEvent.LivingJumpEvent.class, e -> new LivingEvent.LivingJumpEvent(e.getEntityLiving()));
        forward(net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent.class,
                LivingChangeTargetEvent.class, ChangeTarget.class, ChangeTarget::new);
        forward(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Start.class,
                LivingEntityUseItemEvent.Start.class, UseItemStart.class, UseItemStart::new);
        forward(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Tick.class,
                LivingEntityUseItemEvent.Tick.class, UseItemTick.class, UseItemTick::new);
        forward(net.minecraftforge.event.entity.player.ArrowLooseEvent.class,
                ArrowLooseEvent.class, ArrowLoose.class, ArrowLoose::new);
        forward(net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn.class,
                MobSpawnEvent.PositionCheck.class, PositionCheck.class, PositionCheck::new);

        // 实体进出世界、换维度
        forward(net.minecraftforge.event.entity.EntityJoinWorldEvent.class,
                EntityJoinLevelEvent.class, JoinLevel.class, JoinLevel::new);
        // 1.12.2 没有离开世界的事件，由世界监听回调，整个发一次（Forge 总线上没有这个事件，不用分档）
        EntityLeaveTracker.addListener(entity -> KuvaBus.post(new EntityLeaveLevelEvent(entity, entity.world)));
        KuvaBus.provide(EntityLeaveLevelEvent.class);
        forward(net.minecraftforge.event.entity.EntityTravelToDimensionEvent.class,
                EntityTravelToDimensionEvent.class, TravelToDimension.class, TravelToDimension::new);

        // 玩家生命周期
        forward(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent.class,
                PlayerEvent.PlayerLoggedInEvent.class, e -> new PlayerEvent.PlayerLoggedInEvent(e.player));
        forward(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent.class,
                PlayerEvent.PlayerLoggedOutEvent.class, e -> new PlayerEvent.PlayerLoggedOutEvent(e.player));
        forward(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent.class,
                PlayerEvent.PlayerRespawnEvent.class,
                e -> new PlayerEvent.PlayerRespawnEvent(e.player, e.isEndConquered()));
        forward(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent.class,
                PlayerEvent.PlayerChangedDimensionEvent.class,
                e -> new PlayerEvent.PlayerChangedDimensionEvent(e.player, e.fromDim, e.toDim));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.Clone.class,
                PlayerEvent.Clone.class,
                e -> new PlayerEvent.Clone(e.getEntityPlayer(), e.getOriginal(), e.isWasDeath()));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking.class,
                PlayerEvent.StartTracking.class,
                e -> new PlayerEvent.StartTracking(e.getEntityPlayer(), e.getTarget()));

        // 玩家操作
        forward(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed.class,
                PlayerEvent.BreakSpeed.class, BreakSpeed.class, BreakSpeed::new);
        forward(net.minecraftforge.event.world.BlockEvent.BreakEvent.class,
                BlockEvent.BreakEvent.class, BlockBreak.class, BlockBreak::new);
        forward(net.minecraftforge.event.entity.player.EntityItemPickupEvent.class,
                ItemEntityPickupEvent.Pre.class, PickupPre.class, PickupPre::new);
        forward(net.minecraftforge.fml.common.gameevent.PlayerEvent.ItemPickupEvent.class,
                ItemEntityPickupEvent.Post.class,
                e -> new ItemEntityPickupEvent.Post(e.player, e.getOriginalEntity(), e.getStack()));
        forward(net.minecraftforge.event.entity.item.ItemTossEvent.class, ItemTossEvent.class, ItemToss.class, ItemToss::new);
        forward(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open.class,
                PlayerContainerEvent.Open.class,
                e -> new PlayerContainerEvent.Open(e.getEntityPlayer(), e.getContainer()));
        forward(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific.class,
                PlayerInteractEvent.EntityInteractSpecific.class, InteractSpecific.class, InteractSpecific::new);
        forward(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract.class,
                PlayerInteractEvent.EntityInteract.class, InteractEntity.class, InteractEntity::new);
        forward(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class,
                PlayerInteractEvent.RightClickBlock.class, RightClickBlock.class, RightClickBlock::new);
        forward(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem.class,
                PlayerInteractEvent.RightClickItem.class, RightClickItem.class, RightClickItem::new);
        forward(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.class,
                PlayerInteractEvent.LeftClickBlock.class, LeftClickBlock.class, LeftClickBlock::new);

        // tick 和服务器生命周期
        forwardTick(TickEvent.PlayerTickEvent.class,
                target(PlayerTickEvent.Pre.class, PlayerTickEvent.Pre.class,
                        (TickEvent.PlayerTickEvent e) -> new PlayerTickEvent.Pre(e.player)),
                target(PlayerTickEvent.Post.class, PlayerTickEvent.Post.class,
                        (TickEvent.PlayerTickEvent e) -> new PlayerTickEvent.Post(e.player)));
        forwardTick(TickEvent.ServerTickEvent.class,
                target(ServerTickEvent.Pre.class, ServerTickEvent.Pre.class,
                        (TickEvent.ServerTickEvent e) -> new ServerTickEvent.Pre(ALWAYS_HAS_TIME, server())),
                target(ServerTickEvent.Post.class, ServerTickEvent.Post.class,
                        (TickEvent.ServerTickEvent e) -> new ServerTickEvent.Post(ALWAYS_HAS_TIME, server())));
        // 停服两个事件是 FML 生命周期事件，只发给主类，不走 Forge 总线
        ServerLifecycle.listen(FMLServerStoppingEvent.class, e -> KuvaBus.post(new ServerStoppingEvent(server())));
        ServerLifecycle.listen(FMLServerStoppedEvent.class, e -> KuvaBus.post(new ServerStoppedEvent(server())));
        KuvaBus.provide(ServerStoppingEvent.class, ServerStoppedEvent.class);
        // 指令注册由主类在开服时建好 Commands 直接发
        KuvaBus.provide(RegisterCommandsEvent.class);
    }

    // 1.12.2 的服务器 tick 不告诉还剩多少时间，按一直有空算
    private static final BooleanSupplier ALWAYS_HAS_TIME = () -> true;

    private static MinecraftServer server() {
        return FMLCommonHandler.instance().getMinecraftServerInstance();
    }

    // 1.12.2 没有 loadedFromDisk：读区块时实体先进了区块再发加入事件，新放的实体发事件时还没进区块。
    // 玩家登录也走 spawnEntity，照 1.20.1 不算读档
    static boolean loadedFromDisk(net.minecraft.entity.Entity entity) {
        return entity.addedToChunk && !(entity instanceof EntityPlayer);
    }

    // 1.12.2 拿不到位置时给的是 (0, -1, 0)
    @Nullable
    static BlockPos breakPos(@Nullable BlockPos pos) {
        return pos == null || pos.getY() < 0 ? null : pos;
    }

    // ==================== 伤害链 ====================

    static final class IncomingDamage extends LivingIncomingDamageEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingAttackEvent> e;

        IncomingDamage(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
            super(e.getEntityLiving(), e.getSource(), e.getAmount());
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

    static final class Hurt extends LivingHurtEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingHurtEvent> e;

        Hurt(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
            super(e.getEntityLiving(), e.getSource(), e.getAmount());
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

    static final class DamagePre extends LivingDamageEvent.Pre {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingDamageEvent> e;

        DamagePre(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
            super(e.getEntityLiving(), e.getSource(), e.getAmount());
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

    static final class Death extends LivingDeathEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingDeathEvent> e;

        Death(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
            super(e.getEntityLiving(), e.getSource());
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingDropsEvent> e;

        Drops(net.minecraftforge.event.entity.living.LivingDropsEvent e) {
            super(e.getEntityLiving(), e.getSource(), e.getDrops(), e.getLootingLevel(), e.isRecentlyHit());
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingHealEvent> e;

        Heal(net.minecraftforge.event.entity.living.LivingHealEvent e) {
            super(e.getEntityLiving(), e.getAmount());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.AttackEntityEvent> e;

        AttackEntity(net.minecraftforge.event.entity.player.AttackEntityEvent e) {
            super(e.getEntityPlayer(), e.getTarget());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.CriticalHitEvent> e;

        CriticalHit(net.minecraftforge.event.entity.player.CriticalHitEvent e) {
            super(e.getEntityPlayer(), e.getTarget(), e.getOldDamageModifier(), e.isVanillaCritical());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public float getDamageModifier() {
            return e.get().getDamageModifier();
        }

        @Override
        public void setDamageModifier(float damageModifier) {
            e.get().setDamageModifier(damageModifier);
        }
    }

    // ==================== 生物 ====================

    static final class LivingTick extends EntityTickEvent.Pre {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent> e;

        LivingTick(net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent e) {
            super(e.getEntityLiving());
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

    // 1.12.2 的 LivingSetAttackTargetEvent 在目标已经换上之后才发，不能取消、不能改目标。
    // 取消落成事后把目标清掉，改目标落成事后换上；setRevengeTarget 也发这个事件，那种不动反击目标
    static final class ChangeTarget extends LivingChangeTargetEvent {
        private final boolean attackTargetPath;
        private boolean canceled;

        ChangeTarget(net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent e) {
            super(e.getEntityLiving(), e.getTarget());
            this.attackTargetPath = e.getEntityLiving() instanceof EntityLiving mob && mob.getAttackTarget() == e.getTarget();
        }

        @Override
        public void setNewTarget(@Nullable EntityLivingBase newTarget) {
            super.setNewTarget(newTarget);
            if (!this.canceled) {
                this.apply(newTarget);
            }
        }

        @Override
        public boolean isCanceled() {
            return this.canceled;
        }

        @Override
        public void setCanceled(boolean canceled) {
            if (this.canceled == canceled) {
                return;
            }
            this.canceled = canceled;
            this.apply(canceled ? null : this.getNewTarget());
        }

        private void apply(@Nullable EntityLivingBase target) {
            if (!this.attackTargetPath || !(this.getEntity() instanceof EntityLiving mob)) {
                return;
            }
            EntityLivingBase current = mob.getAttackTarget();
            // 只在目标还是这次事件换上的那个（或者是本事件自己清掉的）时才动，别的地方已经又换过就不管
            if (current != target && (current == this.getOriginalTarget() || current == null)) {
                mob.setAttackTarget(target);
            }
        }
    }

    static final class UseItemStart extends LivingEntityUseItemEvent.Start {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Start> e;

        UseItemStart(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Start e) {
            super(e.getEntityLiving(), e.getItem(), e.getDuration());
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Tick> e;

        UseItemTick(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Tick e) {
            super(e.getEntityLiving(), e.getItem(), e.getDuration());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.ArrowLooseEvent> e;

        ArrowLoose(net.minecraftforge.event.entity.player.ArrowLooseEvent e) {
            super(e.getEntityPlayer(), e.getBow(), e.getWorld(), e.getCharge(), e.hasAmmo());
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn> e;

        // 1.12.2 只告诉是不是刷怪笼；这个事件只在服务端的刷怪里发
        PositionCheck(net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn e) {
            super((EntityLiving) e.getEntityLiving(), (WorldServer) e.getWorld(),
                    e.getSpawner() != null ? MobSpawnType.SPAWNER : MobSpawnType.NATURAL, e.getSpawner());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Result getResult() {
            net.minecraftforge.fml.common.eventhandler.Event.Result r = e.get().getResult();
            if (r == net.minecraftforge.fml.common.eventhandler.Event.Result.ALLOW) {
                return Result.SUCCEED;
            }
            return r == net.minecraftforge.fml.common.eventhandler.Event.Result.DENY ? Result.FAIL : Result.DEFAULT;
        }

        @Override
        public void setResult(Result result) {
            e.get().setResult(switch (result) {
                case SUCCEED -> net.minecraftforge.fml.common.eventhandler.Event.Result.ALLOW;
                case FAIL -> net.minecraftforge.fml.common.eventhandler.Event.Result.DENY;
                case DEFAULT -> net.minecraftforge.fml.common.eventhandler.Event.Result.DEFAULT;
            });
        }
    }

    // ==================== 实体进出世界、换维度 ====================

    static final class JoinLevel extends EntityJoinLevelEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.EntityJoinWorldEvent> e;

        JoinLevel(net.minecraftforge.event.entity.EntityJoinWorldEvent e) {
            super(e.getEntity(), e.getWorld(), LogicForwards.loadedFromDisk(e.getEntity()));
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
        private final WeakEventRef<net.minecraftforge.event.entity.EntityTravelToDimensionEvent> e;

        TravelToDimension(net.minecraftforge.event.entity.EntityTravelToDimensionEvent e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed> e;

        BreakSpeed(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed e) {
            super(e.getEntityPlayer(), e.getState(), e.getOriginalSpeed(), breakPos(e.getPos()));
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
        private final WeakEventRef<net.minecraftforge.event.world.BlockEvent.BreakEvent> e;

        BlockBreak(net.minecraftforge.event.world.BlockEvent.BreakEvent e) {
            super(e.getWorld(), e.getPos(), e.getState(), e.getPlayer(), e.getExpToDrop());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getExpToDrop() {
            return e.get().getExpToDrop();
        }

        @Override
        public void setExpToDrop(int exp) {
            e.get().setExpToDrop(exp);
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

    static final class PickupPre extends ItemEntityPickupEvent.Pre {
        private final WeakEventRef<net.minecraftforge.event.entity.player.EntityItemPickupEvent> e;

        PickupPre(net.minecraftforge.event.entity.player.EntityItemPickupEvent e) {
            super(e.getEntityPlayer(), e.getItem());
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

    static final class ItemToss extends ItemTossEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.item.ItemTossEvent> e;

        ItemToss(net.minecraftforge.event.entity.item.ItemTossEvent e) {
            super(e.getEntityItem(), e.getPlayer());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific> e;

        InteractSpecific(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific e) {
            super(e.getEntityPlayer(), e.getHand(), e.getTarget(), e.getLocalPos());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract> e;

        InteractEntity(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
            super(e.getEntityPlayer(), e.getHand(), e.getTarget());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock> e;

        RightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
            super(e.getEntityPlayer(), e.getHand(), e.getPos(), e.getFace(), e.getHitVec());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem> e;

        RightClickItem(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
            super(e.getEntityPlayer(), e.getHand());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock> e;

        LeftClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
            super(e.getEntityPlayer(), e.getPos(), e.getFace());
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
