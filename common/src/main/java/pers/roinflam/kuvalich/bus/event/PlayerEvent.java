package pers.roinflam.kuvalich.bus.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import javax.annotation.Nullable;
import java.util.Optional;

/** Forge：PlayerEvent；NeoForge 1.21.1：PlayerEvent。 */
public abstract class PlayerEvent extends LivingEvent {

    protected PlayerEvent(Player player) {
        super(player);
    }

    @Override
    public Player getEntity() {
        return (Player) super.getEntity();
    }

    /** Forge：PlayerEvent.BreakSpeed；NeoForge 1.21.1：PlayerEvent.BreakSpeed。 */
    public static class BreakSpeed extends PlayerEvent implements ICancellableEvent {

        private final BlockState state;
        private final float originalSpeed;
        private final Optional<BlockPos> pos;
        private float newSpeed;

        public BreakSpeed(Player player, BlockState state, float original, @Nullable BlockPos pos) {
            super(player);
            this.state = state;
            this.originalSpeed = original;
            this.newSpeed = original;
            this.pos = Optional.ofNullable(pos);
        }

        public BlockState getState() {
            return state;
        }

        public float getOriginalSpeed() {
            return originalSpeed;
        }

        public float getNewSpeed() {
            return newSpeed;
        }

        public void setNewSpeed(float newSpeed) {
            this.newSpeed = newSpeed;
        }

        public Optional<BlockPos> getPosition() {
            return pos;
        }
    }

    /** Forge：PlayerEvent.Clone；NeoForge 1.21.1：PlayerEvent.Clone。{@link #getEntity()} 是新玩家对象。 */
    public static class Clone extends PlayerEvent {

        private final Player original;
        private final boolean wasDeath;

        public Clone(Player newPlayer, Player oldPlayer, boolean wasDeath) {
            super(newPlayer);
            this.original = oldPlayer;
            this.wasDeath = wasDeath;
        }

        public Player getOriginal() {
            return original;
        }

        public boolean isWasDeath() {
            return wasDeath;
        }
    }

    /** Forge：PlayerEvent.StartTracking；NeoForge 1.21.1：PlayerEvent.StartTracking。 */
    public static class StartTracking extends PlayerEvent {

        private final Entity target;

        public StartTracking(Player player, Entity target) {
            super(player);
            this.target = target;
        }

        public Entity getTarget() {
            return target;
        }
    }

    /** Forge：PlayerEvent.PlayerLoggedInEvent；NeoForge 1.21.1：PlayerEvent.PlayerLoggedInEvent。 */
    public static class PlayerLoggedInEvent extends PlayerEvent {

        public PlayerLoggedInEvent(Player player) {
            super(player);
        }
    }

    /** Forge：PlayerEvent.PlayerLoggedOutEvent；NeoForge 1.21.1：PlayerEvent.PlayerLoggedOutEvent。 */
    public static class PlayerLoggedOutEvent extends PlayerEvent {

        public PlayerLoggedOutEvent(Player player) {
            super(player);
        }
    }

    /** Forge：PlayerEvent.PlayerRespawnEvent；NeoForge 1.21.1：PlayerEvent.PlayerRespawnEvent。 */
    public static class PlayerRespawnEvent extends PlayerEvent {

        private final boolean endConquered;

        public PlayerRespawnEvent(Player player, boolean endConquered) {
            super(player);
            this.endConquered = endConquered;
        }

        public boolean isEndConquered() {
            return endConquered;
        }
    }

    /** Forge：PlayerEvent.PlayerChangedDimensionEvent；NeoForge 1.21.1：PlayerEvent.PlayerChangedDimensionEvent。 */
    public static class PlayerChangedDimensionEvent extends PlayerEvent {

        private final ResourceKey<Level> from;
        private final ResourceKey<Level> to;

        public PlayerChangedDimensionEvent(Player player, ResourceKey<Level> from, ResourceKey<Level> to) {
            super(player);
            this.from = from;
            this.to = to;
        }

        public ResourceKey<Level> getFrom() {
            return from;
        }

        public ResourceKey<Level> getTo() {
            return to;
        }
    }
}
