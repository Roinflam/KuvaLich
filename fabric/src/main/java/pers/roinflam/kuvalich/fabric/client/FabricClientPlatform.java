package pers.roinflam.kuvalich.fabric.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.impl.client.rendering.FabricShaderProgram;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;
import pers.roinflam.kuvalich.fabric.event.client.FabricTooltips;
import pers.roinflam.kuvalich.mixin.client.platform.GuiGraphicsInvoker;
import pers.roinflam.kuvalich.platform.ClientPlatform;

import java.io.IOException;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class FabricClientPlatform implements ClientPlatform {

    // ForgeGui 两列高度的初值
    private static final int GUI_BASE_HEIGHT = 39;
    private static final float GUI_FAR_PLANE = 21000.0F;
    private static final int FULL_BRIGHT = 15728880;

    private static final Map<KeyMapping, KeyDef> DEFS = new IdentityHashMap<>();
    private static final Map<KeyMapping, Boolean> PHYSICAL_DOWN = new IdentityHashMap<>();

    /** 读物理按键的按键不进原版的「键 → 按键」表，同键的原版绑定照常收得到点击。 */
    public static boolean pollsPhysical(KeyMapping key) {
        KeyDef def = DEFS.get(key);
        return def != null && def.pollPhysical();
    }

    @Override
    public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, ScreenFactory<M, U> factory) {
        MenuScreens.register(type, factory::create);
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        EntityRendererRegistry.register(type, provider);
    }

    // 原版只收会夹到 0~1 的那种；把 call 也换成不夹的，和 Forge 一样
    @Override
    public void registerItemProperty(Item item, ResourceLocation name, ItemPropertyFunction function) {
        ItemProperties.register(item, name, new ClampedItemPropertyFunction() {
            @Override
            public float unclampedCall(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity,
                                       int seed) {
                return function.call(stack, level, entity, seed);
            }

            @Override
            public float call(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                return function.call(stack, level, entity, seed);
            }
        });
    }

    @Override
    public KeyMapping keyMapping(KeyDef def) {
        KeyMapping key = new KeyMapping(def.name(), InputConstants.Type.KEYSYM, def.defaultKey(), def.category());
        DEFS.put(key, def);
        if (def.pollPhysical()) {
            // 构造时已经把自己塞进了键表，重建一次把它拿掉
            KeyMapping.resetMapping();
        }
        return key;
    }

    @Override
    public InputConstants.Key boundKey(KeyMapping key) {
        return KeyBindingHelper.getBoundKeyOf(key);
    }

    // 没有冲突范围，但激活条件照样要看：处决键按下时会清掉同键别的绑定这一下，不看条件的话平时按 X 加载快捷栏也会被吞
    @Override
    public boolean isActiveAndMatches(KeyMapping key, InputConstants.Key input) {
        return !InputConstants.UNKNOWN.equals(input) && input.equals(boundKey(key)) && isActive(DEFS.get(key));
    }

    @Override
    @Nullable
    public Object keyModifier(KeyMapping key) {
        return null;
    }

    @Override
    public boolean claimPress(KeyMapping key) {
        // 物理键不进原版点击队列。按下、松开可能都在两次 tick 之间，直接认已经匹配过的按下事件。
        return pollsPhysical(key) || ClientPlatform.super.claimPress(key);
    }

    @Override
    public int drainPresses(KeyMapping key) {
        KeyDef def = DEFS.get(key);
        if (def == null || !def.pollPhysical()) {
            int presses = 0;
            while (key.consumeClick()) {
                presses++;
            }
            return presses;
        }
        boolean down = physicallyDown(boundKey(key));
        Boolean was = PHYSICAL_DOWN.put(key, down);
        // 和 Forge 一样只有激活时按下才算；界面里打字按到同一个键不算
        return down && !Boolean.TRUE.equals(was) && isActive(def) ? 1 : 0;
    }

    private static boolean isActive(@Nullable KeyDef def) {
        if (def == null) {
            return true;
        }
        boolean inGame = Minecraft.getInstance().screen == null;
        return switch (def.scope()) {
            case IN_GAME -> inGame;
            case GUI -> !inGame;
            case IN_GAME_WHEN -> inGame && def.activeWhen() != null && def.activeWhen().getAsBoolean();
        };
    }

    private static boolean physicallyDown(InputConstants.Key key) {
        if (InputConstants.UNKNOWN.equals(key)) {
            return false;
        }
        long window = Minecraft.getInstance().getWindow().getWindow();
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> false;
        };
    }

    @Override
    public void hookDamageRenderer(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
        FabricClientEvents.hookDamageRenderer(clientTickEnd, afterParticles);
    }

    // Forge 的浮点重载画完会立刻刷新（不在批量绘制里时），只画不刷的话字会被后画的色块盖住
    @Override
    public int drawString(GuiGraphics graphics, Font font, @Nullable String text, float x, float y, int color,
                          boolean shadow) {
        if (text == null) {
            return 0;
        }
        int width = font.drawInBatch(text, x, y, color, shadow, graphics.pose().last().pose(), graphics.bufferSource(),
                Font.DisplayMode.NORMAL, 0, FULL_BRIGHT, font.isBidirectional());
        ((GuiGraphicsInvoker) graphics).kuvalich$flushIfUnmanaged();
        return width;
    }

    @Override
    public int drawString(GuiGraphics graphics, Font font, FormattedCharSequence text, float x, float y, int color,
                          boolean shadow) {
        int width = font.drawInBatch(text, x, y, color, shadow, graphics.pose().last().pose(), graphics.bufferSource(),
                Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
        ((GuiGraphicsInvoker) graphics).kuvalich$flushIfUnmanaged();
        return width;
    }

    // Fabric API 的这个子类建着色器时按名字里的命名空间找文件
    @Override
    public ShaderInstance createShader(ResourceProvider resources, ResourceLocation name, VertexFormat format)
            throws IOException {
        return new FabricShaderProgram(resources, name, format);
    }

    /** 照 ForgeGui 的记法算：血量行、护甲行（Forge 不管有没有护甲都加这一行）。 */
    @Override
    public int hudLeftHeight() {
        Minecraft mc = Minecraft.getInstance();
        if (!drawsSurvivalBars(mc) || !(mc.getCameraEntity() instanceof Player player)) {
            return GUI_BASE_HEIGHT;
        }
        int health = Mth.ceil(player.getHealth());
        float healthMax = Math.max(player.getMaxHealth(), health);
        int absorb = Mth.ceil(player.getAbsorptionAmount());
        int rows = Mth.ceil((healthMax + absorb) / 2.0F / 10.0F);
        int rowHeight = Math.max(10 - (rows - 2), 3);
        int height = GUI_BASE_HEIGHT + rows * rowHeight;
        if (rowHeight != 10) {
            height += 10 - rowHeight;
        }
        return height + 10;
    }

    /** 照 ForgeGui：饥饿条（骑着有血量的坐骑时换成坐骑血量行）、氧气条。 */
    @Override
    public int hudRightHeight() {
        Minecraft mc = Minecraft.getInstance();
        if (!drawsSurvivalBars(mc) || !(mc.getCameraEntity() instanceof Player camera) || mc.player == null) {
            return GUI_BASE_HEIGHT;
        }
        int height = GUI_BASE_HEIGHT;
        Entity vehicle = mc.player.getVehicle();
        if (vehicle == null || !vehicle.showVehicleHealth()) {
            height += 10;
        }
        if (vehicle instanceof LivingEntity mount) {
            int hearts = Math.min((int) (mount.getMaxHealth() + 0.5F) / 2, 30);
            height += (hearts + 9) / 10 * 10;
        }
        if (camera.isEyeInFluid(FluidTags.WATER) || camera.getAirSupply() < camera.getMaxAirSupply()) {
            height += 10;
        }
        return height;
    }

    private static boolean drawsSurvivalBars(Minecraft mc) {
        return !mc.options.hideGui && mc.gameMode != null && mc.gameMode.canHurtPlayer();
    }

    @Override
    public float guiFarPlane() {
        return GUI_FAR_PLANE;
    }

    @Override
    public BakedModel extraModel(ResourceLocation id) {
        return Minecraft.getInstance().getModelManager().getModel(id);
    }

    @Override
    public void renderItemTooltip(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image,
                                  ItemStack stack, int mouseX, int mouseY) {
        FabricTooltips.withStack(stack, () -> graphics.renderTooltip(font, lines, image, mouseX, mouseY));
    }
}
