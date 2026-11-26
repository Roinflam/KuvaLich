package pers.roinflam.kuvalich.client;

import net.minecraft.world.damagesource.DamageSource;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.script.ItemFx;
import pers.roinflam.kuvalich.client.fx.script.KuvaAnimFx;
import pers.roinflam.kuvalich.client.fx.script.LichFx;
import pers.roinflam.kuvalich.client.gui.guide.GuideScreenOpener;
import pers.roinflam.kuvalich.client.mercy.KuvaStateFx;
import pers.roinflam.kuvalich.item.GuideBook;

/**
 * 客户端启动时把「通用代码里要用到客户端能力」的静态钩子接上
 *
 * <p>实体、物品类两端都会加载，不能直接引用客户端类；需要的地方留一个静态钩子，默认值在服务端也能用，
 * 客户端启动完成后在这里换成真实现。别的包要设的钩子写在各自的客户端类里，不往这里加。</p>
 */
public final class KuvaClientHooks {

    private KuvaClientHooks() {
    }

    static void install() {
        // 玄骸说话时的动画计时读演出钟，游戏暂停时跟着停
        AbstractKuva.CLIENT_CLOCK = KuvaFxDirector::clockMs;
        AbstractKuva.CLIENT_FX = new AbstractKuva.ClientFx() {
            @Override
            public void entityEvent(AbstractKuva entity, byte id) {
                LichFx.onEntityEvent(entity, id);
            }

            @Override
            public void swing(AbstractKuva entity) {
                KuvaAnimFx.onSwing(entity);
            }

            @Override
            public void regen(AbstractKuva entity) {
                KuvaStateFx.onRegen(entity);
            }

            @Override
            public void damageEvent(AbstractKuva entity, DamageSource source) {
                KuvaStateFx.onDamageEvent(entity, source);
            }
        };
        AbstractKuvaWeapon.CHARGE_READY_FX = ItemFx::chargeReady;
        GuideBook.OPEN_SCREEN = GuideScreenOpener::open;
    }
}
