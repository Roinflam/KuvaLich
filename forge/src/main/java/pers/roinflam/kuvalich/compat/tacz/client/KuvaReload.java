package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import pers.roinflam.kuvalich.nemesis.KuvaGun;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;

/** 发射冷却结束后只调用一次 TaCZ 原有换弹入口，弹药与取消仍由服务端决定。 */
public final class KuvaReload {
    private record Request(LocalPlayer player, KuvaGun gun, int slot, int mode, long shot, int expires) {}
    private static Request pending;

    private KuvaReload() {}

    public static boolean defer(LocalPlayer player) {
        BrammaDraw.interrupt();
        var held = player.getMainHandItem();
        KuvaGun gun = KuvaGun.of(held);
        if (gun == null || !(held.getItem() instanceof IGun) || !KuvaArmory.gunsEnabled()) return false;
        var local = IClientPlayerGunOperator.fromLocalPlayer(player);
        var sync = IGunOperator.fromLivingEntity(player);
        if (sync.getSynReloadState().getStateType().isReloading()) {
            pending = null;
            return true;
        }
        if (!busy(local, sync)) {
            pending = null;
            return false;
        }
        var data = local.getDataHolder();
        pending = new Request(player, gun, player.getInventory().selected,
                ((IGun) held.getItem()).getFireMode(held).ordinal(),
                data.isShootRecorded ? data.clientShootTimestamp : Long.MIN_VALUE, player.tickCount + (gun == KuvaGun.BRAMMA ? 44 : 30));
        return true;
    }

    static boolean busy(LocalPlayer player) {
        return busy(IClientPlayerGunOperator.fromLocalPlayer(player), IGunOperator.fromLivingEntity(player));
    }

    private static boolean busy(IClientPlayerGunOperator local, IGunOperator sync) {
        return local.getDataHolder().clientStateLock || !local.getDataHolder().isShootRecorded
                || local.getClientShootCoolDown() > 0 || sync.getSynShootCoolDown() > 0
                || sync.getSynDrawCoolDown() > 0 || sync.getSynIsBolting();
    }

    static void tick(LocalPlayer player) {
        var r = pending;
        if (r == null) return;
        pending = null;
        if (player == null || player != r.player || !player.isAlive() || player.isSpectator()
                || player.tickCount > r.expires || Minecraft.getInstance().screen != null
                || player.getInventory().selected != r.slot) return;
        var held = player.getMainHandItem();
        if (KuvaGun.of(held) != r.gun || ((IGun) held.getItem()).getFireMode(held).ordinal() != r.mode) return;
        var sync = IGunOperator.fromLivingEntity(player);
        var local = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (sync.getSynReloadState().getStateType().isReloading()) return;
        long shot = local.getDataHolder().clientShootTimestamp;
        if (r.shot != Long.MIN_VALUE && shot != r.shot) return;
        if (busy(local, sync)) {
            pending = r.shot == Long.MIN_VALUE && local.getDataHolder().isShootRecorded
                    ? new Request(player, r.gun, r.slot, r.mode, shot, r.expires) : r;
        } else if (KuvaArmory.gunsEnabled()) {
            local.reload();
        }
    }
}
