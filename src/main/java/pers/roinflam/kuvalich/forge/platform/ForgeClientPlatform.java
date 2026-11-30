package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.Container;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.IRenderFactory;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.menu.client.MenuScreens;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.mc112.render.WorldStage;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;
import pers.roinflam.kuvalich.platform.ClientPlatform;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class ForgeClientPlatform implements ClientPlatform {

    /** 1.12.2 界面投影是 ortho(…, 1000, 3000) 再往里挪 2000，远裁剪面 3000。 */
    private static final float GUI_FAR_PLANE = 3000.0F;

    private DamageRendererHook damageRenderer;

    @Override
    public <M extends Container, U extends GuiScreen> void registerMenuScreen(MenuType<? extends M> type,
                                                                              ScreenFactory<M, U> factory) {
        MenuScreens.register(type, factory::create);
    }

    /**
     * 预初始化里登记（那时还没有渲染管理器）走 Forge 的工厂表；晚于预初始化登记的直接建好放进渲染管理器的表，
     * 两种时机都行。
     */
    @Override
    public <T extends Entity> void registerEntityRenderer(Class<T> type, IRenderFactory<? super T> factory) {
        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        if (rm == null) {
            RenderingRegistry.registerEntityRenderingHandler(type, factory);
        } else {
            rm.entityRenderMap.put(type, factory.createRenderFor(rm));
        }
    }

    /** 1.12.2 的物品属性本来就不夹到 0~1。 */
    @Override
    public void registerItemProperty(Item item, ResourceLocation name, IItemPropertyGetter function) {
        item.addPropertyOverride(name, function);
    }

    @Override
    public KeyBinding keyMapping(KeyDef def) {
        IKeyConflictContext context;
        switch (def.scope()) {
            case GUI:
                context = KeyConflictContext.GUI;
                break;
            case IN_GAME_WHEN:
                context = new ConditionalKeyContext(Objects.requireNonNull(def.activeWhen(),
                        "IN_GAME_WHEN 的按键要给条件：" + def.name()));
                break;
            default:
                context = KeyConflictContext.IN_GAME;
                break;
        }
        return new KeyBinding(def.name(), context, def.defaultKey(), def.category());
    }

    @Override
    public int boundKey(KeyBinding key) {
        return key.getKeyCode();
    }

    @Override
    public boolean isActiveAndMatches(KeyBinding key, int keyCode) {
        return key.isActiveAndMatches(keyCode);
    }

    @Override
    public Object keyModifier(KeyBinding key) {
        return key.getKeyModifier();
    }

    @Override
    public int drainPresses(KeyBinding key) {
        int presses = 0;
        while (key.isPressed()) {
            presses++;
        }
        return presses;
    }

    @Override
    public synchronized void hookDamageRenderer(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
        if (damageRenderer != null) {
            throw new IllegalStateException("伤害数字已经接上了");
        }
        damageRenderer = new DamageRendererHook(clientTickEnd, afterParticles);
        MinecraftForge.EVENT_BUS.register(damageRenderer);
    }

    @Override
    public int drawString(GuiGraphics graphics, Font font, @Nullable String text, float x, float y, int color,
                          boolean shadow) {
        return graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public int drawString(GuiGraphics graphics, Font font, FormattedCharSequence text, float x, float y, int color,
                          boolean shadow) {
        return graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public int hudLeftHeight() {
        return GuiIngameForge.left_height;
    }

    @Override
    public int hudRightHeight() {
        return GuiIngameForge.right_height;
    }

    @Override
    public float guiFarPlane() {
        return GUI_FAR_PLANE;
    }

    /** 1.12.2：走 Forge 的原版提示框，行转成带 § 码的字符串，RGB 色就近落到 16 色。 */
    @Override
    public void renderItemTooltip(GuiGraphics graphics, Font font, List<Component> lines, ItemStack stack, int mouseX,
                                  int mouseY) {
        List<String> legacy = new ArrayList<>(lines.size());
        for (Component line : lines) {
            legacy.add(line.toVanilla().getFormattedText());
        }
        graphics.renderVanillaTooltip(font, legacy, stack, mouseX, mouseY);
    }

    @Nullable
    @Override
    public TooltipPlacement fireTooltipPre(ItemStack stack, List<String> lines, int mouseX, int mouseY,
                                           int screenWidth, int screenHeight, int maxWidth, Font font) {
        RenderTooltipEvent.Pre e = new RenderTooltipEvent.Pre(stack, lines, mouseX, mouseY, screenWidth, screenHeight,
                maxWidth, font.renderer());
        if (MinecraftForge.EVENT_BUS.post(e)) {
            return null;
        }
        FontRenderer fr = e.getFontRenderer();
        return new TooltipPlacement(e.getX(), e.getY(), e.getScreenWidth(), e.getScreenHeight(), e.getMaxWidth(),
                fr == font.renderer() ? font : Font.of(fr));
    }

    @Override
    public TooltipColors fireTooltipColor(ItemStack stack, List<String> lines, int x, int y, Font font,
                                          TooltipColors original) {
        RenderTooltipEvent.Color e = new RenderTooltipEvent.Color(stack, lines, x, y, font.renderer(),
                original.background(), original.borderStart(), original.borderEnd());
        MinecraftForge.EVENT_BUS.post(e);
        return new TooltipColors(e.getBackground(), e.getBorderStart(), e.getBorderEnd());
    }

    @Override
    public void fireTooltipPostBackground(ItemStack stack, List<String> lines, int x, int y, Font font, int width,
                                          int height) {
        GuiGraphics.flushPending();
        MinecraftForge.EVENT_BUS.post(new RenderTooltipEvent.PostBackground(stack, lines, x, y, font.renderer(),
                width, height));
    }

    @Override
    public void fireTooltipPostText(ItemStack stack, List<String> lines, int x, int y, Font font, int width,
                                    int height) {
        GuiGraphics.flushPending();
        MinecraftForge.EVENT_BUS.post(new RenderTooltipEvent.PostText(stack, lines, x, y, font.renderer(),
                width, height));
    }

    /**
     * 伤害数字的两个监听。第一次用到伤害数字时才挂上 Forge 总线，不进自带总线，
     * 在 Forge 监听表里的位置要和改造前一样（都是 NORMAL 的实例监听、登记时刻相同）。
     * 1.12.2：「粒子画完」那一刻换成 {@code RenderWorldLastEvent}，场子同本模组的世界阶段事件。
     */
    public static final class DamageRendererHook {

        private final Runnable clientTickEnd;
        private final Consumer<PoseStack> afterParticles;

        DamageRendererHook(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
            this.clientTickEnd = clientTickEnd;
            this.afterParticles = afterParticles;
        }

        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent evt) {
            if (evt.phase == TickEvent.Phase.END) {
                clientTickEnd.run();
            }
        }

        @SubscribeEvent
        public void onRenderWorldLast(RenderWorldLastEvent event) {
            WorldStage.Context ctx = WorldStage.begin(event.getPartialTicks());
            try {
                afterParticles.accept(ctx.pose);
            } finally {
                WorldStage.end();
            }
        }
    }
}
