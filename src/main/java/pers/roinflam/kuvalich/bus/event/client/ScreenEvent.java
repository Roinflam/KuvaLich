package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.client.gui.GuiScreen;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: ScreenEvent；NeoForge 1.21.1: ScreenEvent
public abstract class ScreenEvent extends Event {

    /** 事件所属的屏；{@link Opening} 里是要打开的那个。 */
    public abstract GuiScreen getScreen();

    /** {@code Minecraft#setScreen} 换上新屏之前。取消就不换。 */
    public abstract static class Opening extends ScreenEvent implements ICancellableEvent {

        public abstract GuiScreen getNewScreen();
    }

    public abstract static class Closing extends ScreenEvent {
    }

    public abstract static class Render extends ScreenEvent {

        public abstract GuiGraphics getGuiGraphics();

        public abstract float getPartialTick();

        /** 取消就这一帧不画这个屏。 */
        public abstract static class Pre extends Render implements ICancellableEvent {
        }

        public abstract static class Post extends Render {
        }
    }

    public abstract static class MouseButtonPressed extends ScreenEvent {

        public abstract int getButton();

        /** 取消就屏收不到这次点击。 */
        public abstract static class Pre extends MouseButtonPressed implements ICancellableEvent {
        }
    }
}
