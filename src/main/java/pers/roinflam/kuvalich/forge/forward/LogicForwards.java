package pers.roinflam.kuvalich.forge.forward;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.gameevent.TickEvent;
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
                LivingEvent.LivingJumpEvent.class, e -> new LivingEvent.LivingJumpEvent(e.getEntity()));
        forward(net.minecraftforge.event.entity.living.LivingChangeTargetEvent.class,
                LivingChangeTargetEvent.class, ChangeTarget.class, ChangeTarget::new);
        forward(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Start.class,
                LivingEntityUseItemEvent.Start.class, UseItemStart.class, UseItemStart::new);
        forward(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Tick.class,
                LivingEntityUseItemEvent.Tick.class, UseItemTick.class, UseItemTick::new);
        forward(net.minecraftforge.event.entity.player.ArrowLooseEvent.class,
                ArrowLooseEvent.class, ArrowLoose.class, ArrowLoose::new);
        forward(net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck.class,
                MobSpawnEvent.PositionCheck.class, PositionCheck.class, PositionCheck::new);

        // 实体进出世界、换维度
        forward(net.minecraftforge.event.entity.EntityJoinWorldEvent.class,
                EntityJoinLevelEvent.class, JoinLevel.class, JoinLevel::new);
        forward(net.minecraftforge.event.entity.EntityLeaveLevelEvent.class,
                EntityLeaveLevelEvent.class, e -> new EntityLeaveLevelEvent(e.getEntity(), e.getLevel()));
        forward(net.minecraftforge.event.entity.EntityTravelToDimensionEvent.class,
                EntityTravelToDimensionEvent.class, TravelToDimension.class, TravelToDimension::new);

        // 玩家生命周期
        forward(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent.class,
                PlayerEvent.PlayerLoggedInEvent.class, e -> new PlayerEvent.PlayerLoggedInEvent(e.getEntity()));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.class,
                PlayerEvent.PlayerLoggedOutEvent.class, e -> new PlayerEvent.PlayerLoggedOutEvent(e.getEntity()));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent.class,
                PlayerEvent.PlayerRespawnEvent.class,
                e -> new PlayerEvent.PlayerRespawnEvent(e.getEntity(), e.isEndConquered()));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent.class,
                PlayerEvent.PlayerChangedDimensionEvent.class,
                e -> new PlayerEvent.PlayerChangedDimensionEvent(e.getEntity(), e.getFrom(), e.getTo()));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.Clone.class,
                PlayerEvent.Clone.class, e -> new PlayerEvent.Clone(e.getEntity(), e.getOriginal(), e.isWasDeath()));
        forward(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking.class,
                PlayerEvent.StartTracking.class, e -> new PlayerEvent.StartTracking(e.getEntity(), e.getTarget()));

        // 玩家操作
        forward(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed.class,
                PlayerEvent.BreakSpeed.class, BreakSpeed.class, BreakSpeed::new);
        forward(net.minecraftforge.event.level.BlockEvent.BreakEvent.class,
                BlockEvent.BreakEvent.class, BlockBreak.class, BlockBreak::new);
        forward(net.minecraftforge.event.entity.player.EntityItemPickupEvent.class,
                ItemEntityPickupEvent.Pre.class, PickupPre.class, PickupPre::new);
        forward(net.minecraftforge.event.entity.player.PlayerEvent.ItemPickupEvent.class,
                ItemEntityPickupEvent.Post.class,
                e -> new ItemEntityPickupEvent.Post(e.getEntity(), e.getOriginalEntity(), e.getStack()));
        forward(net.minecraftforge.event.entity.item.ItemTossEvent.class, ItemTossEvent.class, ItemToss.class, ItemToss::new);
        forward(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open.class,
                PlayerContainerEvent.Open.class, e -> new PlayerContainerEvent.Open(e.getEntity(), e.getContainer()));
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
                target(ServerTickEvent.Pre.class, ServerTickEvent.Pre.class, LogicForwards::serverTickPre),
                target(ServerTickEvent.Post.class, ServerTickEvent.Post.class, LogicForwards::serverTickPost));
        forward(net.minecraftforge.event.server.ServerStoppingEvent.class,
                ServerStoppingEvent.class, e -> new ServerStoppingEvent(e.getServer()));
        forward(net.minecraftforge.fml.common.event.FMLServerStoppedEvent.class,
                ServerStoppedEvent.class, e -> new ServerStoppedEvent(e.getServer()));
        forward(net.minecraftforge.event.RegisterCommandsEvent.class, RegisterCommandsEvent.class,
                e -> new RegisterCommandsEvent(e.getDispatcher(), e.getCommandSelection(), e.getBuildContext()));
    }

    // haveTime 每次读都要现问 Forge 事件；只经弱引用拿，免得包装对象拴住 Forge 事件
    private static ServerTickEvent.Pre serverTickPre(TickEvent.ServerTickEvent e) {
        WeakEventRef<TickEvent.ServerTickEvent> ref = new WeakEventRef<>(e);
        return new ServerTickEvent.Pre(() -> ref.get().haveTime(), e.getServer());
    }

    private static ServerTickEvent.Post serverTickPost(TickEvent.ServerTickEvent e) {
        WeakEventRef<TickEvent.ServerTickEvent> ref = new WeakEventRef<>(e);
        return new ServerTickEvent.Post(() -> ref.get().haveTime(), e.getServer());
    }

    // ==================== 伤害链 ====================

    static final class IncomingDamage extends LivingIncomingDamageEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingAttackEvent> e;

        IncomingDamage(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
            super(e.getEntity(), e.getSource(), e.getAmount());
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
            super(e.getEntity(), e.getSource(), e.getAmount());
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
            super(e.getEntity(), e.getSource(), e.getAmount());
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingDropsEvent> e;

        Drops(net.minecraftforge.event.entity.living.LivingDropsEvent e) {
            super(e.getEntity(), e.getSource(), e.getDrops(), e.getLootingLevel(), e.isRecentlyHit());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.AttackEntityEvent> e;

        AttackEntity(net.minecraftforge.event.entity.player.AttackEntityEvent e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.CriticalHitEvent> e;

        CriticalHit(net.minecraftforge.event.entity.player.CriticalHitEvent e) {
            super(e.getEntity(), e.getTarget(), e.getOldDamageModifier(), e.isVanillaCritical());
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
            super(e.getEntity());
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

    static final class ChangeTarget extends LivingChangeTargetEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingChangeTargetEvent> e;

        ChangeTarget(net.minecraftforge.event.entity.living.LivingChangeTargetEvent e) {
            super(e.getEntity(), e.getOriginalTarget());
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityLivingBase getNewTarget() {
            return e.get().getNewTarget();
        }

        @Override
        public void setNewTarget(EntityLivingBase newTarget) {
            e.get().setNewTarget(newTarget);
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Start> e;

        UseItemStart(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Start e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Tick> e;

        UseItemTick(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Tick e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.ArrowLooseEvent> e;

        ArrowLoose(net.minecraftforge.event.entity.player.ArrowLooseEvent e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck> e;

        PositionCheck(net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck e) {
            super(e.getEntity(), e.getLevel(), e.getSpawnType(), e.getSpawner());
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
        private final WeakEventRef<net.minecraftforge.event.level.BlockEvent.BreakEvent> e;

        // Forge 的 BreakEvent 只能用 Level 构造，getLevel() 声明成 LevelAccessor 而已
        BlockBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
            super((World) e.getLevel(), e.getPos(), e.getState(), e.getPlayer(), e.getExpToDrop());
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
            super(e.getEntity(), e.getItem());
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific> e;

        InteractSpecific(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract> e;

        InteractEntity(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock> e;

        RightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem> e;

        RightClickItem(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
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
        private final WeakEventRef<net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock> e;

        LeftClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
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
