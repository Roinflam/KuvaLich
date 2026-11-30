package pers.roinflam.kuvalich.init;

import pers.roinflam.kuvalich.mc112.registry.Registries;
import net.minecraft.enchantment.Enchantment;
import pers.roinflam.kuvalich.enchantment.*;
import pers.roinflam.kuvalich.platform.Services;

import java.util.function.Supplier;

/**
 * 附魔注册类（1.20.1版本）
 * Enchantment registration class (1.20.1 version)
 *
 * 注意：所有附魔类的构造函数都是无参的，参数在各自类内部定义
 * Note: All enchantment classes have parameterless constructors, parameters are defined internally
 */
public class KuvaLichEnchantments {

    private static <T extends Enchantment> Supplier<T> register(String name, Supplier<T> factory) {
        return Services.registry().register(Registries.ENCHANTMENT, name, factory);
    }

    public static void init() {
    }

    /**
     * 经验之运
     * Experience Collector
     *
     * 效果：挖掘方块时额外获得经验
     * Effect: Gain extra experience when mining blocks
     */
    public static final Supplier<Enchantment> EXPERIENCE_COLLECTOR =
            register("experience_collector", ExperienceCollectorEnchantment::new);

    /**
     * 灭骸
     * Requiem Destroyed
     *
     * 效果：
     * 1. 大幅加快安魂方块的挖掘速度
     * 2. 增加安魂矿石的经验掉落
     * 3. 增加安魂卡片和模组的掉落几率
     */
    public static final Supplier<Enchantment> REQUIEM_DESTROYED =
            register("requiem_destroyed", RequiemDestroyedEnchantment::new);

    /**
     * 斩杀
     * Lethal
     *
     * 效果：对生命值越低的敌人造成越高的额外伤害
     * Effect: Deal more damage to enemies with lower health
     */
    public static final Supplier<Enchantment> LETHAL =
            register("lethal", LethalEnchantment::new);

    /**
     * 先攻
     * First Strike
     *
     * 效果：对满血敌人造成额外伤害，并获得经验
     * Effect: Deal extra damage to enemies at full health and gain experience
     */
    // 1.12.2 沿用 2.0.0 的注册名：物品上的附魔按数字编号存、靠世界里的注册名对回来，改名会让老物品上的这个附魔消失
    public static final Supplier<Enchantment> FIRST_STRIKE =
            register("firststrike", FirstStrikeEnchantment::new);

    /**
     * 护卫
     * Escort
     *
     * 效果：满血时大幅减少受到的伤害
     * Effect: Greatly reduce damage taken when at full health
     */
    public static final Supplier<Enchantment> ESCORT =
            register("escort", EscortEnchantment::new);

    /**
     * 死亡抵抗
     * Death Resistance
     *
     * 效果：提供对致命伤害的抵抗
     * Effect: Provide resistance to lethal damage
     */
    public static final Supplier<Enchantment> DEATH_RESISTANCE =
            register("death_resistance", DeathResistanceEnchantment::new);
}