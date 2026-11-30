package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderGuiEvent；NeoForge 1.21.1: RenderGuiEvent
public abstract class RenderGuiEvent extends Event {

    public abstract GuiGraphics getGuiGraphics();

    /** 取消就整个 HUD 这一帧不画。 */
    public abstract static class Pre extends RenderGuiEvent implements ICancellableEvent {
    }

    public abstract static class Post extends RenderGuiEvent {
    }
}
