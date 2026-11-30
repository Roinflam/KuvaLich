package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: InputEvent；NeoForge 1.21.1: InputEvent
public abstract class InputEvent extends Event {

    /** 键盘按键，键码和动作是 GLFW 的值。 */
    public abstract static class Key extends InputEvent {

        public abstract int getKey();

        public abstract int getScanCode();

        public abstract int getAction();
    }

    public abstract static class MouseButton extends InputEvent {

        public abstract int getButton();

        public abstract int getAction();

        /** 原版处理完这次点击之后。 */
        public abstract static class Post extends MouseButton {
        }
    }

    /** 不在界面里时滚轮滚动。取消就不切快捷栏。 */
    public abstract static class MouseScrollingEvent extends InputEvent implements ICancellableEvent {
    }

    /** 攻击、使用、选取方块三个键触发、原版动手之前。取消就不做，{@link #setSwingHand} 决定取消时还挥不挥手。 */
    public abstract static class InteractionKeyMappingTriggered extends InputEvent implements ICancellableEvent {

        public abstract void setSwingHand(boolean value);

        public abstract boolean shouldSwingHand();
    }
}
