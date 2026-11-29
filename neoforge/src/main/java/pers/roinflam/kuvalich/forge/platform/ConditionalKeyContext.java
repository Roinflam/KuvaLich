package pers.roinflam.kuvalich.forge.platform;

import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

import java.util.function.BooleanSupplier;

/**
 * 游戏里且条件成立时才激活。和「游戏里」互相算冲突：NeoForge 判不带修饰键的按键能不能触发时，
 * 冲突范围和「游戏里」不冲突的，按住 Shift / Ctrl / Alt 就不算数。
 */
final class ConditionalKeyContext implements IKeyConflictContext {

    private final BooleanSupplier condition;

    ConditionalKeyContext(BooleanSupplier condition) {
        this.condition = condition;
    }

    @Override
    public boolean isActive() {
        return KeyConflictContext.IN_GAME.isActive() && condition.getAsBoolean();
    }

    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return other == this || other == KeyConflictContext.IN_GAME;
    }
}
