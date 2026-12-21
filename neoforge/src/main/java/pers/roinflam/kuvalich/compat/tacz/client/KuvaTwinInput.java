package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.client.input.InteractKey;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

public final class KuvaTwinInput {
    private static boolean pendingLeft;
    private static boolean firedLeft;
    private static boolean held;

    private KuvaTwinInput() {
    }

    public static boolean equipped(LocalPlayer player) {
        return player != null && !player.isSpectator()
                && KuvaGun.of(player.getMainHandItem()) == KuvaGun.TWIN_STUBBAS;
    }

    public static boolean tick(LocalPlayer player) {
        if (!equipped(player)) {
            if (held) release();
            pendingLeft = firedLeft = false;
            return false;
        }
        var operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (operator.isAim()) operator.aim(false);
        poll(operator, ShootKey.SHOOT_KEY.isDown(), AimKey.AIM_KEY.isDown());
        return true;
    }

    private static void release() {
        held = false;
        LocalPlayerSprint.stopSprint = false;
        SoundPlayManager.resetDryFireSound();
    }

    private static void poll(IClientPlayerGunOperator operator, boolean left, boolean right) {
        if (!(left || right) || !InputExtraCheck.isInGame() || InteractKey.INTERACT_KEY.isDown()) {
            if (held) release();
            LocalPlayerSprint.stopSprint = false;
            return;
        }
        held = true;
        LocalPlayerSprint.stopSprint = true;
        // 两键共用 TaCZ 的一次请求。等待冷却、换弹和空击都不能推进交替顺序。
        boolean previous = pendingLeft;
        pendingLeft = left && (!right || !firedLeft);
        if (operator.shoot() != ShootResult.SUCCESS) pendingLeft = previous;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fire(GunFireEvent event) {
        if (event.getLogicalSide() != LogicalSide.CLIENT || event.getShooter() != Minecraft.getInstance().player
                || KuvaGun.of(event.getGunItemStack()) != KuvaGun.TWIN_STUBBAS) return;
        // 实际击发可能晚于按键释放，不能到播放动画时才读鼠标。
        firedLeft = pendingLeft;
        TimelessAPI.getGunDisplay(event.getGunItemStack()).ifPresent(display -> {
            var machine = display.getAnimationStateMachine();
            if (machine != null && machine.isInitialized()) {
                machine.trigger(firedLeft ? "kuva_left" : "kuva_right");
            }
        });
    }

    public static boolean firedLeft() {
        return firedLeft;
    }

    public static boolean pendingLeft() {
        return pendingLeft;
    }
}
