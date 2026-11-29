package pers.roinflam.kuvalich.event;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * 冒险指南发放的 NeoForge 监听，逻辑在 {@link BookGive}。
 * <p>
 * 实例在 {@code commonSetup} 里手动挂到 NeoForge 总线，比注解登记的监听晚，在登录、重生两档里排在本模组别的监听后面。
 * 改成本模组总线的注解监听会提前到构造期、换掉这个位置，所以照旧直接挂 NeoForge 总线。
 * </p>
 *
 * @author RoinFlam
 */
public class BookGiveHandler {

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        BookGive.tryGive(event.getEntity());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        BookGive.tryGive(event.getEntity());
    }
}
