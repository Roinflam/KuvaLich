package pers.roinflam.kuvalich.bus.event.client;

import net.minecraft.world.level.LevelAccessor;
import pers.roinflam.kuvalich.bus.Event;

// Forge: LevelEvent（只转 Unload）；NeoForge 1.21.1: LevelEvent
// Forge 上服务端世界卸载也发这个事件，本模组只有客户端在听，所以放这里、只由客户端转发
public abstract class LevelEvent extends Event {

    public abstract LevelAccessor getLevel();

    public abstract static class Unload extends LevelEvent {
    }
}
