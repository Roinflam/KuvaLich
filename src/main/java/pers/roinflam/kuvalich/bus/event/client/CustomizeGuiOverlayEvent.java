package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import java.util.List;

// Forge: CustomizeGuiOverlayEvent；NeoForge 1.21.1: CustomizeGuiOverlayEvent
public abstract class CustomizeGuiOverlayEvent extends Event {

    public abstract GuiGraphics getGuiGraphics();

    /** 每条 Boss 血条画之前发一次。取消就不画这一条，下一条照样往下挪 {@link #getIncrement()}。 */
    public abstract static class BossEventProgress extends CustomizeGuiOverlayEvent implements ICancellableEvent {

        public abstract LerpingBossEvent getBossEvent();

        public abstract int getY();

        public abstract int getIncrement();

        public abstract void setIncrement(int increment);
    }

    public abstract static class DebugText extends CustomizeGuiOverlayEvent {

        /** F3 调试屏左栏的行，可以直接往里加。 */
        public abstract List<String> getLeft();
    }
}
