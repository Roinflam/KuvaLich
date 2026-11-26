package pers.roinflam.kuvalich.bus.event.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import pers.roinflam.kuvalich.bus.Event;

// Forge: ContainerScreenEvent；NeoForge 1.21.1: ContainerScreenEvent
public abstract class ContainerScreenEvent extends Event {

    public abstract AbstractContainerScreen<?> getContainerScreen();

    public abstract static class Render extends ContainerScreenEvent {

        public abstract GuiGraphics getGuiGraphics();

        /** 画完界面标题、物品栏标签之后，坐标已平移到界面左上角。 */
        public abstract static class Foreground extends Render {
        }
    }
}
