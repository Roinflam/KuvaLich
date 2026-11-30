package pers.roinflam.kuvalich.mc112.damage;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.passive.EntityWaterMob;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

// 1.20.1 MobType。1.12.2 的 EnumCreatureAttribute 少了 WATER：鱿鱼、守卫者在 1.12.2 报「未定义」，
// 1.20.1 是 WATER，词条按 WATER 分支，所以这里按类补回来。
public final class MobType {

    public static final MobType UNDEFINED = new MobType("undefined", EnumCreatureAttribute.UNDEFINED);
    public static final MobType UNDEAD = new MobType("undead", EnumCreatureAttribute.UNDEAD);
    public static final MobType ARTHROPOD = new MobType("arthropod", EnumCreatureAttribute.ARTHROPOD);
    public static final MobType ILLAGER = new MobType("illager", EnumCreatureAttribute.ILLAGER);
    public static final MobType WATER = new MobType("water", EnumCreatureAttribute.UNDEFINED);

    private final String name;
    private final EnumCreatureAttribute vanilla;

    private MobType(String name, EnumCreatureAttribute vanilla) {
        this.name = name;
        this.vanilla = vanilla;
    }

    @Nonnull
    public static MobType of(@Nonnull EntityLivingBase entity) {
        return classify(entity.getClass(), entity.getCreatureAttribute());
    }

    // 子类自己报了别的类型就照它的；报「未定义」的水生生物和守卫者（含远古守卫者）算 WATER
    @Nonnull
    public static MobType classify(@Nonnull Class<?> entityClass, @Nullable EnumCreatureAttribute attribute) {
        if (attribute != null && attribute != EnumCreatureAttribute.UNDEFINED) {
            return fromVanilla(attribute);
        }
        if (EntityWaterMob.class.isAssignableFrom(entityClass) || EntityGuardian.class.isAssignableFrom(entityClass)) {
            return WATER;
        }
        return UNDEFINED;
    }

    @Nonnull
    public static MobType fromVanilla(@Nonnull EnumCreatureAttribute attribute) {
        switch (attribute) {
            case UNDEAD:
                return UNDEAD;
            case ARTHROPOD:
                return ARTHROPOD;
            case ILLAGER:
                return ILLAGER;
            default:
                return UNDEFINED;
        }
    }

    @Nonnull
    public EnumCreatureAttribute toVanilla() {
        return vanilla;
    }

    @Override
    public String toString() {
        return name;
    }
}
