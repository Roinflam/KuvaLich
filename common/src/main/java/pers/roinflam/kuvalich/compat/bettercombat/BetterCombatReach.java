package pers.roinflam.kuvalich.compat.bettercombat;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.function.Function;

/** Better Combat 按自己的表找目标，不看交互距离属性。攻击范围词条和棱晶真理巨剑的加长经它的扩展接口补上，不编译依赖它。 */
public final class BetterCombatReach {
    private static final String API = "net.bettercombat.api.client.AttackRangeExtensions";

    private BetterCombatReach() {
    }

    public static void hook() {
        if (!Services.platform().isModLoaded("bettercombat")) return;
        try {
            Class<?> operation = Class.forName(API + "$Operation");
            Object add = operation.getField("ADD").get(null);
            Constructor<?> modifier = Class.forName(API + "$Modifier").getConstructor(double.class, operation);
            Method player = Class.forName(API + "$Context").getMethod("player");
            Function<Object, Object> source = context -> {
                try {
                    return modifier.newInstance(extra((Player) player.invoke(context)), add);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            };
            Class.forName(API).getMethod("register", Function.class).invoke(null, source);
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtil.warn("Better Combat 的攻击距离接口对不上，攻击范围词条对它的挥砍不生效: " + e);
        }
    }

    private static double extra(Player player) {
        ItemStack held = player.getMainHandItem();
        if (WeaponTrait.of(held.getItem()) == null && !WeaponModuleHandler.hasBase(held)) return 0;
        Attribute reach = Services.attributes().entityReach();
        AttributeInstance value = reach == null ? null : player.getAttribute(reach);
        return value == null ? 0 : value.getValue() - value.getBaseValue();
    }
}
