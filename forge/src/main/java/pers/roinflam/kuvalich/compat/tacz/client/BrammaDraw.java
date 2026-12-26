package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.DiscreteTrackArray;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import pers.roinflam.kuvalich.compat.tacz.BrammaPull;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

import java.util.Map;
import java.util.WeakHashMap;

public final class BrammaDraw {
    static final BrammaDraw INPUT = new BrammaDraw();

    private final Map<DiscreteTrackArray, Integer> drawTracks = new WeakHashMap<>();
    private final BrammaPull pull = new BrammaPull();
    private LocalPlayer owner;
    private ItemStack bow = ItemStack.EMPTY;
    private int slot, track = -1, spent = -1, retry;
    private GunAnimationStateContext context;
    private boolean full;
    private boolean held, pad, queued;

    public static boolean equipped(LocalPlayer player) {
        return player != null && KuvaGun.of(player.getMainHandItem()) == KuvaGun.BRAMMA && KuvaArmory.gunsEnabled();
    }

    public static boolean active() {
        return INPUT.pull.active();
    }

    public static void poll(LocalPlayer player, boolean inGame, boolean down) {
        if (!INPUT.pad) INPUT.input(player, inGame, down);
    }

    public static boolean controller(LocalPlayer player, boolean inGame, boolean down) {
        INPUT.pad = down && inGame;
        return INPUT.input(player, inGame, down);
    }

    /** 蓄力途中不看开火冷却：击杀叠层掉了会让冷却倒着长回来，不能因此把弦松掉。 */
    private static boolean usable(LocalPlayer player) {
        if (!equipped(player) || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return false;
        var held = player.getMainHandItem();
        var synced = IGunOperator.fromLivingEntity(player);
        return held.getItem() instanceof IGun item && item.getCurrentAmmoCount(held) > 0
                && synced.getSynDrawCoolDown() <= 0 && !synced.getSynIsBolting()
                && synced.getSynMeleeCoolDown() <= 0 && !synced.getSynReloadState().getStateType().isReloading();
    }

    private static boolean ready(LocalPlayer player) {
        return usable(player) && !KuvaReload.busy(player);
    }

    // 弓的经验、叠层会随时写进物品，拿整份数据比对的话打着打着就断弦
    private boolean valid(LocalPlayer player) {
        return owner == player && player != null && slot == player.getInventory().selected && usable(player);
    }

    private void beginAnimation() {
        var display = TimelessAPI.getGunDisplay(bow).orElse(null);
        if (display == null) return;
        var machine = display.getAnimationStateMachine();
        if (machine == null || !machine.isInitialized()) return;
        var ctx = machine.getContext();
        if (ctx == null || !ctx.hasAnimationPrototype("pull")) return;
        machine.trigger("inspect_retreat");
        // 同一控制器复用独立的叠加轨。切换资源后，旧控制器可随模型一起释放。
        context = ctx;
        track = drawTracks.computeIfAbsent(ctx.getTrackArray(), unused -> ctx.getAsSingletonTrack(ctx.addTrackLine()));
        ctx.runAnimation("pull", track, true, ObjectAnimation.PlayType.PLAY_ONCE_HOLD.ordinal(), 0);
        ctx.pauseAnimation(track);
    }

    private void end(boolean firing) {
        pull.cancel();
        if (context != null && context.getStateMachine() != null && context.getStateMachine().isInitialized()) {
            if (firing) context.stopAnimation(track);
            else context.runAnimation("relax", track, true, ObjectAnimation.PlayType.PLAY_ONCE_STOP.ordinal(), .11f);
        }
        track = -1;
        context = null;
        bow = ItemStack.EMPTY;
        owner = null;
    }

    static void interrupt() {
        if (active()) INPUT.end(false);
    }

    boolean input(LocalPlayer player, boolean inGame, boolean down) {
        // 冷却、装箭时先按住也算数，弓一好就接着拉
        if (down && !held) queued = true;
        held = down;
        if (!inGame || (pull.active() && !valid(player))) {
            if (pull.active()) end(false);
            queued = false;
            return false;
        }
        long now = Util.getMillis();
        if (!pull.active()) {
            if (!down) queued = false;
            else if (queued && ready(player)) begin(player, now);
            return false;
        }
        return switch (pull.step(now, down)) {
            case HOLD -> false;
            case DROP -> {
                end(false);
                yield false;
            }
            case LOOSE -> loose(player, now);
        };
    }

    private void begin(LocalPlayer player, long now) {
        var stack = player.getMainHandItem();
        if (!pull.begin(now, WarframeTaczBridge.getFireRateMod(stack, player))) return;
        queued = false;
        owner = player;
        slot = player.getInventory().selected;
        bow = stack.copy();
        full = false;
        beginAnimation();
        player.playSound(SoundEvents.CROSSBOW_LOADING_START, .46f, 1.34f);
    }

    private boolean loose(LocalPlayer player, long now) {
        var result = IClientPlayerGunOperator.fromLocalPlayer(player).shoot();
        if ((result == ShootResult.COOL_DOWN || result == ShootResult.IS_SPRINTING) && !pull.late(now)) return false;
        boolean success = result == ShootResult.SUCCESS;
        end(success);
        if (success) spent = player.tickCount;
        return success;
    }

    /**
     * 每刻看弓上还有没有箭，不靠开火时发的那一次请求：切枪、开界面、服务端没认都会把它弄丢，丢了就得手动按 R。
     */
    private void refill(LocalPlayer player) {
        if (IGunOperator.fromLivingEntity(player).getSynReloadState().getStateType().isReloading()) {
            spent = -1;
            return;
        }
        var stack = player.getMainHandItem();
        if (pull.active() || player.tickCount < retry || !(stack.getItem() instanceof AbstractGunItem item)) return;
        boolean empty = item.getCurrentAmmoCount(stack) <= 0;
        if (spent >= 0 && (player.tickCount < spent || player.tickCount - spent > 200)) spent = -1;
        // 创造模式下 TaCZ 不查弹量，满弓也会照装一遍
        if (!empty && (spent < 0 || queued || !item.canReload(player, stack)) || KuvaReload.busy(player)) return;
        var local = IClientPlayerGunOperator.fromLocalPlayer(player);
        local.reload();
        // 上了锁才是真发出去了，等服务端回话；没发出去多半是弹量还没同步过来
        retry = player.tickCount + (local.getDataHolder().clientStateLock ? 20 : 4);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var player = Minecraft.getInstance().player;
        if (!equipped(player) || !InputExtraCheck.isInGame()) {
            if (pull.active()) end(false);
            held = player != null && ShootKey.SHOOT_KEY.isDown();
            pad = queued = false;
            retry = 0;
        } else if (pull.active() && !valid(player)) {
            end(false);
        } else {
            refill(player);
        }
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) {
        if (!pull.active() || event.phase != TickEvent.Phase.START) return;
        sample();
    }

    void sample() {
        float progress = pull.fraction(Util.getMillis());
        if (context != null && context.getStateMachine() != null && context.getStateMachine().isInitialized()) {
            context.setAnimationProgress(track, Math.min(.999f, progress), true);
        }
        if (progress >= 1 && !full) {
            full = true;
            owner.playSound(SoundEvents.TRIPWIRE_CLICK_ON, .52f, 1.66f);
        }
    }
}
