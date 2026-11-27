package pers.roinflam.kuvalich.fabric.event.client;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.client.ContainerScreenEvent;
import pers.roinflam.kuvalich.bus.event.client.ScreenEvent;

import org.jetbrains.annotations.Nullable;

/**
 * 界面那几种事件在 Fabric 上的落点。画界面前后、点鼠标走 Fabric API 的按屏回调（每次 init 后重新挂），
 * 开关界面和容器前景由 {@code mixin/client/screen} 调过来。
 * <p>
 * Fabric API 画界面前的回调不能取消，{@link ScreenEvent.Render.Pre} 在这里取消不起作用（本模组没有取消它的监听）。
 * </p>
 */
public final class FabricScreens {

    private static boolean reentry;

    private FabricScreens() {
    }

    public static void init() {
        KuvaBus.provide(
                ScreenEvent.Opening.class,
                ScreenEvent.Closing.class,
                ScreenEvent.Render.Pre.class,
                ScreenEvent.Render.Post.class,
                ScreenEvent.MouseButtonPressed.Pre.class,
                ContainerScreenEvent.Render.Foreground.class);

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            ScreenEvents.beforeRender(screen).register((s, g, mouseX, mouseY, partialTick) -> {
                if (KuvaBus.hasListeners(RenderPre.class)) {
                    KuvaBus.post(new RenderPre(s, g, partialTick));
                }
            });
            ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, partialTick) -> {
                if (KuvaBus.hasListeners(RenderPost.class)) {
                    KuvaBus.post(new RenderPost(s, g, partialTick));
                }
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) ->
                    !KuvaBus.hasListeners(MousePressedPre.class)
                            || !KuvaBus.post(new MousePressedPre(s, button)).isCanceled());
        });
    }

    /**
     * {@code Minecraft#setScreen} 开头。Forge 在把空界面换成标题 / 死亡界面之后、旧界面 {@code removed()} 之前发
     * 打开和关闭事件，原版是先 {@code removed()} 再换，所以换的那一步这里先做掉，换出来的界面重新调一次 setScreen 交给原版。
     *
     * @return true 时这次调用不往下走
     */
    public static boolean beforeSetScreen(Minecraft mc, @Nullable Screen screen) {
        if (reentry) {
            reentry = false;
            return false;
        }
        boolean opening = KuvaBus.hasListeners(Opening.class);
        boolean closing = KuvaBus.hasListeners(Closing.class);
        if (!opening && !closing) {
            return false;
        }
        Screen target = screen == null && opening ? substitute(mc) : screen;
        Screen old = mc.screen;
        if (target != null && opening && KuvaBus.post(new Opening(target)).isCanceled()) {
            return true;
        }
        if (old != null && target != old && closing) {
            KuvaBus.post(new Closing(old));
        }
        if (target != screen) {
            reentry = true;
            try {
                mc.setScreen(target);
            } finally {
                reentry = false;
            }
            return true;
        }
        return false;
    }

    // 同原版 setScreen 里那一段；死了但不显示死亡界面的情况（直接重生）留给原版
    @Nullable
    private static Screen substitute(Minecraft mc) {
        if (mc.level == null) {
            return new TitleScreen();
        }
        if (mc.player != null && mc.player.isDeadOrDying() && mc.player.shouldShowDeathScreen()) {
            return new DeathScreen(null, mc.level.getLevelData().isHardcore());
        }
        return null;
    }

    public static void containerForeground(AbstractContainerScreen<?> screen, GuiGraphics g) {
        if (KuvaBus.hasListeners(Foreground.class)) {
            KuvaBus.post(new Foreground(screen, g));
        }
    }

    // ==================== 事件 ====================

    static final class Opening extends ScreenEvent.Opening {
        private final Screen screen;

        Opening(Screen screen) {
            this.screen = screen;
        }

        @Override
        public Screen getScreen() {
            return screen;
        }

        @Override
        public Screen getNewScreen() {
            return screen;
        }
    }

    static final class Closing extends ScreenEvent.Closing {
        private final Screen screen;

        Closing(Screen screen) {
            this.screen = screen;
        }

        @Override
        public Screen getScreen() {
            return screen;
        }
    }

    static final class RenderPre extends ScreenEvent.Render.Pre {
        private final Screen screen;
        private final GuiGraphics g;
        private final float partialTick;

        RenderPre(Screen screen, GuiGraphics g, float partialTick) {
            this.screen = screen;
            this.g = g;
            this.partialTick = partialTick;
        }

        @Override
        public Screen getScreen() {
            return screen;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }
    }

    static final class RenderPost extends ScreenEvent.Render.Post {
        private final Screen screen;
        private final GuiGraphics g;
        private final float partialTick;

        RenderPost(Screen screen, GuiGraphics g, float partialTick) {
            this.screen = screen;
            this.g = g;
            this.partialTick = partialTick;
        }

        @Override
        public Screen getScreen() {
            return screen;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }
    }

    static final class MousePressedPre extends ScreenEvent.MouseButtonPressed.Pre {
        private final Screen screen;
        private final int button;

        MousePressedPre(Screen screen, int button) {
            this.screen = screen;
            this.button = button;
        }

        @Override
        public Screen getScreen() {
            return screen;
        }

        @Override
        public int getButton() {
            return button;
        }
    }

    static final class Foreground extends ContainerScreenEvent.Render.Foreground {
        private final AbstractContainerScreen<?> screen;
        private final GuiGraphics g;

        Foreground(AbstractContainerScreen<?> screen, GuiGraphics g) {
            this.screen = screen;
            this.g = g;
        }

        @Override
        public AbstractContainerScreen<?> getContainerScreen() {
            return screen;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }
    }
}
