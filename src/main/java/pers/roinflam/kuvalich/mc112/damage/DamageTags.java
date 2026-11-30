package pers.roinflam.kuvalich.mc112.damage;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.item.EntityFireworkRocket;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.entity.projectile.EntityLlamaSpit;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.util.DamageSource;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

// 1.20.1 的伤害类型标签。1.12.2 没有数据驱动的标签，按 DamageSource 上的布尔标记和类型名判断；
// 本模组自己的伤害源实现 Tagged，按自己声明的标签走。
public final class DamageTags {

    public static final String IS_PROJECTILE = "minecraft:is_projectile";
    public static final String IS_EXPLOSION = "minecraft:is_explosion";
    public static final String IS_FIRE = "minecraft:is_fire";
    public static final String IS_FALL = "minecraft:is_fall";
    public static final String IS_LIGHTNING = "minecraft:is_lightning";
    public static final String IS_DROWNING = "minecraft:is_drowning";
    public static final String WITCH_RESISTANT_TO = "minecraft:witch_resistant_to";
    public static final String BYPASSES_ARMOR = "minecraft:bypasses_armor";
    public static final String BYPASSES_SHIELD = "minecraft:bypasses_shield";
    public static final String BYPASSES_INVULNERABILITY = "minecraft:bypasses_invulnerability";
    public static final String BYPASSES_RESISTANCE = "minecraft:bypasses_resistance";
    public static final String BYPASSES_EFFECTS = "minecraft:bypasses_effects";
    public static final String BYPASSES_ENCHANTMENTS = "minecraft:bypasses_enchantments";

    // 别的模组自己 new 的同名伤害源常常不调 setProjectile，按类型名再兜一层
    private static final Set<String> PROJECTILE_TYPES;

    static {
        Set<String> s = new HashSet<>();
        s.add(DamageTypes.ARROW);
        s.add(DamageTypes.THROWN);
        s.add(DamageTypes.FIREBALL);
        PROJECTILE_TYPES = Collections.unmodifiableSet(s);
    }

    public interface Tagged {
        // 返回 null 表示这个标签自己不管，交回按原版标记判断
        Boolean hasDamageTag(@Nonnull String tag);
    }

    private DamageTags() {
    }

    public static boolean is(@Nonnull DamageSource source, @Nonnull String tag) {
        if (source instanceof Tagged) {
            Boolean own = ((Tagged) source).hasDamageTag(tag);
            if (own != null) {
                return own;
            }
        }
        switch (tag) {
            case IS_PROJECTILE:
                return source.isProjectile() || PROJECTILE_TYPES.contains(source.getDamageType())
                        || isProjectileEntity(source.getImmediateSource());
            case IS_EXPLOSION:
                return source.isExplosion();
            case IS_FIRE:
                return source.isFireDamage();
            case IS_FALL:
                return DamageTypes.FALL.equals(source.getDamageType());
            case IS_LIGHTNING:
                return DamageTypes.LIGHTNING_BOLT.equals(source.getDamageType());
            case IS_DROWNING:
                return DamageTypes.DROWN.equals(source.getDamageType());
            case WITCH_RESISTANT_TO:
                // 1.12.2 的荆棘也带魔法标记，1.20.1 的荆棘同样在这个标签里
                return source.isMagicDamage();
            case BYPASSES_ARMOR:
            case BYPASSES_SHIELD:
                return source.isUnblockable();
            case BYPASSES_INVULNERABILITY:
            case BYPASSES_RESISTANCE:
                return source.canHarmInCreative();
            case BYPASSES_EFFECTS:
                return source.isDamageAbsolute();
            default:
                return false;
        }
    }

    // 1.20.1 source.is(DamageTypes.X)：比的是类型名
    public static boolean isType(@Nonnull DamageSource source, @Nonnull String type) {
        return type.equals(source.getDamageType());
    }

    // 1.20.1 的 instanceof Projectile。1.12.2 的 IProjectile 只有箭和投掷物实现，火球、羊驼唾沫、潜影贝导弹、
    // 鱼钩、烟花得逐个补上；凋零骷髅头、羊驼唾沫、潜影贝导弹走的是普通生物伤害，标签也只能靠这个认
    public static boolean isProjectileEntity(@Nullable Entity entity) {
        return entity instanceof IProjectile || entity instanceof EntityFireball
                || entity instanceof EntityLlamaSpit || entity instanceof EntityShulkerBullet
                || entity instanceof EntityFishHook || entity instanceof EntityFireworkRocket;
    }
}
