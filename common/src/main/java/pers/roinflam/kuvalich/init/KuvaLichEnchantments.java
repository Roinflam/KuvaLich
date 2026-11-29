package pers.roinflam.kuvalich.init;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import pers.roinflam.kuvalich.utils.KuvaEnchants;

/**
 * 本模组的六个附魔。1.21.1 的附魔是数据包注册表里的条目（data/kuvalich/enchantment/*.json），这里只留键；
 * 效果逻辑在 enchantment 包里各自的事件监听里。
 * 键名就是旧存档里物品上存的附魔 id，不能改，改了旧物品上的附魔第一次读档就丢。
 */
public final class KuvaLichEnchantments {

    private KuvaLichEnchantments() {
    }

    public static void init() {
    }

    public static final ResourceKey<Enchantment> EXPERIENCE_COLLECTOR = KuvaEnchants.key("experience_collector");

    public static final ResourceKey<Enchantment> REQUIEM_DESTROYED = KuvaEnchants.key("requiem_destroyed");

    public static final ResourceKey<Enchantment> LETHAL = KuvaEnchants.key("lethal");

    public static final ResourceKey<Enchantment> FIRST_STRIKE = KuvaEnchants.key("first_strike");

    public static final ResourceKey<Enchantment> ESCORT = KuvaEnchants.key("escort");

    public static final ResourceKey<Enchantment> DEATH_RESISTANCE = KuvaEnchants.key("death_resistance");
}
