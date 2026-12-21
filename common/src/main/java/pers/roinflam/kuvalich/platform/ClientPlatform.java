package pers.roinflam.kuvalich.platform;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 只有客户端才有的平台能力。签名里全是客户端类型，只许客户端代码经 {@link Services#client()} 取。
 */
public interface ClientPlatform {

    <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, ScreenFactory<M, U> factory);

    <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider);

    /** Forge 上属性值不夹到 0~1（它的登记收的是不夹的那种函数），Fabric 实现要照这个来。 */
    void registerItemProperty(Item item, ResourceLocation name, ItemPropertyFunction function);

    /**
     * 按定义造一个按键（只造，不登记；登记由客户端入口在各自平台的时机做）。
     * Forge 上按 {@link KeyDef#scope()} 配冲突范围；Fabric 没有冲突范围和修饰键。
     */
    KeyMapping keyMapping(KeyDef def);

    /** 按键现在绑的键（玩家可能改过）。 */
    InputConstants.Key boundKey(KeyMapping key);

    /** 这个按键此刻激活、而且绑的就是 {@code input}。Forge 上看冲突范围和修饰键，Fabric 只比键。 */
    boolean isActiveAndMatches(KeyMapping key, InputConstants.Key input);

    /**
     * 按键的修饰键，只用来比较「是不是同一个」和察觉玩家改了没有；Fabric 上没有修饰键，一律返回同一个值。
     */
    @Nullable
    Object keyModifier(KeyMapping key);

    /**
     * 取走这一 tick 攒下的按下次数。Forge 上就是一直 {@code consumeClick()} 到没有；
     * Fabric 上 {@link KeyDef#pollPhysical()} 的按键改读按键的物理状态，按下沿算一次。
     */
    int drainPresses(KeyMapping key);

    /** 物理按下事件到达时，先收下分给这个绑定的点击，保留加载器对组合键的优先级。 */
    default boolean claimPress(KeyMapping key) {
        return drainPresses(key) > 0;
    }

    /**
     * 伤害数字渲染接到客户端 tick 末尾和「粒子画完」那一刻。第一次用到伤害数字时调一次，再调抛异常。
     * Forge 上是在这一刻往 Forge 总线挂监听，不进自带总线。
     */
    void hookDamageRenderer(Runnable clientTickEnd, Consumer<PoseStack> afterParticles);

    /** 浮点坐标画字。Forge 上调它自己的浮点重载；Fabric 包一层，不在批量绘制里时画完立刻刷新。 */
    int drawString(GuiGraphics graphics, Font font, @Nullable String text, float x, float y, int color, boolean shadow);

    int drawString(GuiGraphics graphics, Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow);

    /** 带命名空间建着色器（原版只有按字符串名的构造，会去 {@code minecraft} 命名空间下找文件）。 */
    ShaderInstance createShader(ResourceProvider resources, ResourceLocation name, VertexFormat format) throws IOException;

    /** 原版 HUD 左右两列（血条、饥饿条一侧）已经占到离底边多高。 */
    int hudLeftHeight();

    int hudRightHeight();

    /** 界面绘制的远裁剪面。 */
    float guiFarPlane();

    /**
     * 取客户端入口额外登记、没有方块状态或物品对应的模型。两边烘焙后的键不同：
     * NeoForge 是 {@code standalone} 变体，Fabric 走它自己的变体，所以经平台取。没烘出来时返回缺失模型。
     */
    BakedModel extraModel(ResourceLocation id);

    /** 画物品提示框，带上物品本身（别的模组改提示框外观时认得出是哪个物品）。 */
    void renderItemTooltip(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image,
                           ItemStack stack, int mouseX, int mouseY);

    /**
     * @param name          翻译键
     * @param defaultKey    默认键（GLFW 键码）
     * @param category      按键设置里的分组翻译键
     * @param scope         什么时候算激活
     * @param activeWhen    {@link KeyScope#IN_GAME_WHEN} 的额外条件，别的范围填 null
     * @param pollPhysical  Fabric 上改读物理按键状态（一个键在原版里只能绑给一个按键，和原版按键同键时靠这个）
     */
    record KeyDef(String name, int defaultKey, String category, KeyScope scope,
                  @Nullable BooleanSupplier activeWhen, boolean pollPhysical) {
    }

    /** 原版的 {@code MenuScreens.ScreenConstructor} 不公开，自己定一个同形的。 */
    @FunctionalInterface
    interface ScreenFactory<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> {
        U create(M menu, Inventory inventory, Component title);
    }

    enum KeyScope {
        /** 只在游戏里（没开界面）。 */
        IN_GAME,
        /** 只在界面里。 */
        GUI,
        /**
         * 游戏里且 {@link KeyDef#activeWhen()} 成立。Forge 上冲突范围和「游戏里」互相算冲突，
         * 不然按住 Shift / Ctrl / Alt 时这个键不触发。
         */
        IN_GAME_WHEN
    }
}
