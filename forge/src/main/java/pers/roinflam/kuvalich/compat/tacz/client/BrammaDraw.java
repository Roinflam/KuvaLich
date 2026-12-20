package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.DiscreteTrackArray;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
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
    private int slot, track = -1;
    private GunAnimationStateContext context;
    private boolean full;
    private boolean held, pad;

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

    private static boolean ready(LocalPlayer player) {
        if (!equipped(player) || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return false;
        var held = player.getMainHandItem();
        var local = IClientPlayerGunOperator.fromLocalPlayer(player);
        var synced = IGunOperator.fromLivingEntity(player);
        return held.getItem() instanceof IGun item && item.getCurrentAmmoCount(held) > 0
                && local.getDataHolder().isShootRecorded && !local.getDataHolder().clientStateLock
                && local.getClientShootCoolDown() <= 0 && synced.getSynShootCoolDown() <= 0
                && synced.getSynDrawCoolDown() <= 0 && !synced.getSynIsBolting()
                && synced.getSynMeleeCoolDown() <= 0 && !synced.getSynReloadState().getStateType().isReloading();
    }

    private boolean valid(LocalPlayer player) {
        return owner == player && player != null && slot == player.getInventory().selected
                && ItemStack.isSameItemSameTags(bow, player.getMainHandItem()) && ready(player);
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
        boolean pressed = down && !held;
        held = down;
        if (!inGame || (pull.active() && !valid(player))) {
            if (pull.active()) end(false);
            return false;
        }
        long now = Util.getMillis();
        if (pressed && ready(player)) {
            var stack = player.getMainHandItem();
            if (!pull.begin(now, WarframeTaczBridge.getFireRateMod(stack, player))) return false;
            owner = player;
            slot = player.getInventory().selected;
            bow = stack.copy();
            full = false;
            beginAnimation();
            player.playSound(SoundEvents.CROSSBOW_LOADING_START, .46f, 1.34f);
        }
        if (down || !pull.active()) return false;
        if (!pull.release(now)) {
            end(false);
            return false;
        }
        var local = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean success = local.shoot() == ShootResult.SUCCESS;
        end(success);
        if (success) KuvaReload.defer(player);
        return success;
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var player = Minecraft.getInstance().player;
        if (!equipped(player) || !InputExtraCheck.isInGame()) {
            if (pull.active()) end(false);
            held = player != null && ShootKey.SHOOT_KEY.isDown();
            pad = false;
        } else if (pull.active() && !valid(player)) {
            end(false);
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
