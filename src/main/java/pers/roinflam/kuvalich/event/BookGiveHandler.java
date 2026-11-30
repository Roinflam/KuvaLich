package pers.roinflam.kuvalich.event;

import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * 冒险指南发放的 Forge 监听，逻辑在 {@link BookGive}。
 * <p>
 * 实例在主类 {@code init} 里手动挂到 Forge 总线（1.20.1 是 {@code commonSetup}），比注解登记的监听晚，在登录、重生两档里排在本模组别的监听后面。
 * 改成本模组总线的注解监听会提前到构造期、换掉这个位置，所以照旧直接挂 Forge 总线。
 * </p>
 *
 * @author RoinFlam
 */
public class BookGiveHandler {

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        BookGive.tryGive(event.player);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        BookGive.tryGive(event.player);
    }
}
