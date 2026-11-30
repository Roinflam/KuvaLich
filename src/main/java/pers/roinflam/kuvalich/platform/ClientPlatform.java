package pers.roinflam.kuvalich.platform;

import com.github.bsideup.jabel.Desugar;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.IRenderFactory;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 只有客户端才有的平台能力。签名里全是客户端类型，只许客户端代码经 {@link Services#client()} 取。
 */
public interface ClientPlatform {

    /** 菜单类型对应的界面；服务端开菜单后客户端按菜单编号找到这里建界面。 */
    <M extends Container, U extends GuiScreen> void registerMenuScreen(MenuType<? extends M> type,
                                                                       ScreenFactory<M, U> factory);

    /** 1.12.2：渲染器要在 preInit 登记，那时实体还没注册，按实体类登记。 */
    <T extends Entity> void registerEntityRenderer(Class<T> type, IRenderFactory<? super T> factory);

    /** 属性值不夹到 0~1。 */
    void registerItemProperty(Item item, ResourceLocation name, IItemPropertyGetter function);

    /**
     * 按定义造一个按键（只造，不登记；登记由客户端入口做）。
     * 按 {@link KeyDef#scope()} 配冲突范围。
     */
    KeyBinding keyMapping(KeyDef def);

    /** 按键现在绑的键（玩家可能改过）。1.12.2：LWJGL 2 键码，鼠标键是 按钮号 - 100。 */
    int boundKey(KeyBinding key);

    /** 这个按键此刻激活、而且绑的就是 {@code keyCode}。看冲突范围和修饰键。 */
    boolean isActiveAndMatches(KeyBinding key, int keyCode);

    /** 按键的修饰键，只用来比较「是不是同一个」和察觉玩家改了没有。 */
    @Nullable
    Object keyModifier(KeyBinding key);

    /** 取走这一 tick 攒下的按下次数，一直 {@code isPressed()} 到没有。 */
    int drainPresses(KeyBinding key);

    /** 伤害数字渲染接到客户端 tick 末尾和「粒子画完」那一刻。第一次用到伤害数字时调一次，再调抛异常。 */
    void hookDamageRenderer(Runnable clientTickEnd, Consumer<PoseStack> afterParticles);

    /** 浮点坐标画字。 */
    int drawString(GuiGraphics graphics, Font font, @Nullable String text, float x, float y, int color, boolean shadow);

    int drawString(GuiGraphics graphics, Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow);

    /** 原版 HUD 左右两列（血条、饥饿条一侧）已经占到离底边多高。 */
    int hudLeftHeight();

    int hudRightHeight();

    /** 界面绘制的远裁剪面。 */
    float guiFarPlane();

    /** 画物品提示框，带上物品本身（别的模组改提示框外观时认得出是哪个物品）。1.12.2：没有提示框图片。 */
    void renderItemTooltip(GuiGraphics graphics, Font font, List<Component> lines, ItemStack stack, int mouseX, int mouseY);

    // 自己画整块提示框时照原版的顺序发这四个事件给别的模组（Pre → Color → PostBackground → PostText）。
    // 1.12.2：事件里的行是带 § 码的字符串，传的是给别的模组看的那份，它们改了也不影响自己画的。

    /**
     * 原版提示框画之前那个事件，坐标是鼠标位置。被取消返回 null；
     * 否则返回别的模组改过之后的位置、屏幕尺寸、最大宽度和字体。
     */
    @Nullable
    TooltipPlacement fireTooltipPre(ItemStack stack, List<String> lines, int mouseX, int mouseY,
                                    int screenWidth, int screenHeight, int maxWidth, Font font);

    /** 定配色。{@code x}、{@code y} 是文字区左上角（不含 3 像素内边距和边框）。返回别的模组改过之后的颜色。 */
    TooltipColors fireTooltipColor(ItemStack stack, List<String> lines, int x, int y, Font font, TooltipColors original);

    /** 背景和边框画完。{@code width}、{@code height} 是文字区的宽高。 */
    void fireTooltipPostBackground(ItemStack stack, List<String> lines, int x, int y, Font font, int width, int height);

    /** 文字画完。 */
    void fireTooltipPostText(ItemStack stack, List<String> lines, int x, int y, Font font, int width, int height);

    @Desugar
    record TooltipPlacement(int x, int y, int screenWidth, int screenHeight, int maxWidth, Font font) {
    }

    /** ARGB。原版默认 0xF0100010、0x505000FF、0x5028007F。 */
    @Desugar
    record TooltipColors(int background, int borderStart, int borderEnd) {
    }

    /**
     * @param name         翻译键
     * @param defaultKey   默认键（1.12.2：LWJGL 2 键码）
     * @param category     按键设置里的分组翻译键
     * @param scope        什么时候算激活
     * @param activeWhen   {@link KeyScope#IN_GAME_WHEN} 的额外条件，别的范围填 null
     * @param pollPhysical 改读物理按键状态（和原版按键同键时靠这个）
     */
    @Desugar
    record KeyDef(String name, int defaultKey, String category, KeyScope scope,
                  @Nullable BooleanSupplier activeWhen, boolean pollPhysical) {
    }

    @FunctionalInterface
    interface ScreenFactory<M extends Container, U extends GuiScreen> {
        U create(M menu, InventoryPlayer inventory, Component title);
    }

    enum KeyScope {
        /** 只在游戏里（没开界面）。 */
        IN_GAME,
        /** 只在界面里。 */
        GUI,
        /**
         * 游戏里且 {@link KeyDef#activeWhen()} 成立。冲突范围和「游戏里」互相算冲突，
         * 不然按住 Shift / Ctrl / Alt 时这个键不触发。
         */
        IN_GAME_WHEN
    }
}
