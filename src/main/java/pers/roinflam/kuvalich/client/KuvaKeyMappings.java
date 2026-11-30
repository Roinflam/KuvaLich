package pers.roinflam.kuvalich.client;

import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import pers.roinflam.kuvalich.client.mercy.MercyPrompt;
import pers.roinflam.kuvalich.platform.ClientPlatform.KeyDef;
import pers.roinflam.kuvalich.platform.ClientPlatform.KeyScope;
import pers.roinflam.kuvalich.platform.Services;

import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 本模组的按键。这里只声明，登记由客户端入口按各自平台的时机做；按下之后做什么由各自的界面类自己处理
 *
 * <ul>
 *   <li>{@link #ARCHIVE}：在灭骸之扉界面里打开玄骸档案、在档案里关掉它，默认 K。只在界面里认：
 *       游戏里按 K 不会开档案，也不和别的模组游戏中用的 K（常见的是百科、图鉴类）互相报冲突；</li>
 *   <li>{@link #MERCY}：对倒地的玄骸或奴仆动手处决，默认 X（和星际战甲一样）。只在处决小牌亮着、或自己正在处决时
 *       才算激活，这时同键的别的按键这一下不触发；别的时候 X 照旧归原版「加载快捷栏」和别的模组，不用为了它改键。
 *       Forge 只把按键分给激活中的映射，所以平时按 X 根本落不到这里；激活范围和「游戏里」互相算冲突，
 *       不然按住 Shift / Ctrl / Alt 时不带修饰键的映射不算数，蹲着按 X 会处决不了。
 *       代价是控制设置里同键的游戏内按键照旧标红，实际按的时候分得开。</li>
 * </ul>
 */
public final class KuvaKeyMappings {

    /** 控制设置里的分类名（语言键） */
    public static final String CATEGORY = "key.categories.kuvalich";

    /** 玄骸档案（只在灭骸之扉和档案界面里认） */
    public static final KeyBinding ARCHIVE = Services.client().keyMapping(new KeyDef("key.kuvalich.lich_archive",
            Keyboard.KEY_K, CATEGORY, KeyScope.GUI, null, false));

    /** 怜悯之击（只在有目标可处决时激活） */
    public static final KeyBinding MERCY = Services.client().keyMapping(new KeyDef("key.kuvalich.mercy",
            Keyboard.KEY_X, CATEGORY, KeyScope.IN_GAME_WHEN, MercyPrompt::mercyKeyActive, true));

    private KuvaKeyMappings() {
    }

    public static List<KeyBinding> all() {
        return Compat.listOf(ARCHIVE, MERCY);
    }
}
