package pers.roinflam.kuvalich.bus.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import javax.annotation.Nullable;

/**
 * Forge：PlayerInteractEvent；NeoForge 1.21.1：PlayerInteractEvent。
 * 下面几种都可取消，取消则这次操作不生效；Forge 上方块那两种取消时顺带把用方块、用物品都设成拒绝，转发直接取消原事件，照样生效。
 */
public abstract class PlayerInteractEvent extends PlayerEvent {

    private final InteractionHand hand;
    private final BlockPos pos;
    @Nullable
    private final Direction face;

    protected PlayerInteractEvent(Player player, InteractionHand hand, BlockPos pos, @Nullable Direction face) {
        super(player);
        this.hand = hand;
        this.pos = pos;
        this.face = face;
    }

    public InteractionHand getHand() {
        return hand;
    }

    public ItemStack getItemStack() {
        return getEntity().getItemInHand(hand);
    }

    public BlockPos getPos() {
        return pos;
    }

    @Nullable
    public Direction getFace() {
        return face;
    }

    public Level getLevel() {
        return getEntity().level();
    }

    /** Forge：PlayerInteractEvent.EntityInteractSpecific；NeoForge 1.21.1：PlayerInteractEvent.EntityInteractSpecific。 */
    public static class EntityInteractSpecific extends PlayerInteractEvent implements ICancellableEvent {

        private final Vec3 localPos;
        private final Entity target;

        public EntityInteractSpecific(Player player, InteractionHand hand, Entity target, Vec3 localPos) {
            super(player, hand, target.blockPosition(), null);
            this.localPos = localPos;
            this.target = target;
        }

        public Vec3 getLocalPos() {
            return localPos;
        }

        public Entity getTarget() {
            return target;
        }
    }

    /** Forge：PlayerInteractEvent.EntityInteract；NeoForge 1.21.1：PlayerInteractEvent.EntityInteract。 */
    public static class EntityInteract extends PlayerInteractEvent implements ICancellableEvent {

        private final Entity target;

        public EntityInteract(Player player, InteractionHand hand, Entity target) {
            super(player, hand, target.blockPosition(), null);
            this.target = target;
        }

        public Entity getTarget() {
            return target;
        }
    }

    /** Forge：PlayerInteractEvent.RightClickBlock；NeoForge 1.21.1：PlayerInteractEvent.RightClickBlock。 */
    public static class RightClickBlock extends PlayerInteractEvent implements ICancellableEvent {

        private final BlockHitResult hitVec;

        public RightClickBlock(Player player, InteractionHand hand, BlockPos pos, BlockHitResult hitVec) {
            super(player, hand, pos, hitVec.getDirection());
            this.hitVec = hitVec;
        }

        public BlockHitResult getHitVec() {
            return hitVec;
        }
    }

    /** Forge：PlayerInteractEvent.RightClickItem；NeoForge 1.21.1：PlayerInteractEvent.RightClickItem。 */
    public static class RightClickItem extends PlayerInteractEvent implements ICancellableEvent {

        public RightClickItem(Player player, InteractionHand hand) {
            super(player, hand, player.blockPosition(), null);
        }
    }

    /** Forge：PlayerInteractEvent.LeftClickBlock；NeoForge 1.21.1：PlayerInteractEvent.LeftClickBlock。 */
    public static class LeftClickBlock extends PlayerInteractEvent implements ICancellableEvent {

        public LeftClickBlock(Player player, BlockPos pos, Direction face) {
            super(player, InteractionHand.MAIN_HAND, pos, face);
        }
    }
}
