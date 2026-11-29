package pers.roinflam.kuvalich.module.warframe;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nonnull;

/**
 * 战甲护盾写吸收值都走这里。
 *
 * <p>1.21.1 的 {@code setAbsorptionAmount} 会把值夹到「最大吸收量」属性上，玩家默认是 0，直接设值护盾永远是 0、也不报错。
 * 这里在那个属性上挂一个本模组的加法修饰符，记的是本模组给的那份盾：设值前按需抬高，吸收被打掉之后跟着往下缩，
 * 别的来源（吸收药水、别的模组）的上限不动它，这样药水到期时原版按上限夹吸收值，夹掉的也只是药水那份。</p>
 *
 * <p>修饰符只跟着吸收值往下缩、不按「吸收 − 其它上限」每次重算：已有 20 点盾时喝吸收 I，吸收值还是 20、上限 +4，
 * 重算会把修饰符算成 16，药水到期盾就掉成 16。只在服务端调。</p>
 */
public final class AbsorptionShield {

    public static final ResourceLocation ID = KuvaIds.of(Reference.MOD_ID, "warframe_shield");

    private AbsorptionShield() {
    }

    /** 把吸收值设成 {@code newAbsorption}（照 1.20.1 的式子算好，不用管上限），需要时先抬高本模组那份上限 */
    public static void grant(@Nonnull LivingEntity entity, float newAbsorption) {
        AttributeInstance attribute = entity.getAttribute(Attributes.MAX_ABSORPTION);
        if (attribute != null) {
            double kept = Math.min(currentExtra(attribute), newAbsorption);
            double extra = Math.max(0.0D, Math.max(newAbsorption - capOther(attribute), kept));
            setExtra(attribute, extra);
        }
        entity.setAbsorptionAmount(newAbsorption);
    }

    /** 吸收值变少之后把本模组那份上限缩成「min(旧值, 当前吸收)」，为 0 就摘掉；没挂修饰符的什么都不做 */
    public static void afterAbsorb(@Nonnull LivingEntity entity) {
        if (entity.level().isClientSide) {
            return;
        }
        // 先只查不建：getAttribute 在没有这份属性实例时会当场建一个
        if (!entity.getAttributes().hasModifier(Attributes.MAX_ABSORPTION, ID)) {
            return;
        }
        AttributeInstance attribute = entity.getAttribute(Attributes.MAX_ABSORPTION);
        if (attribute == null) {
            return;
        }
        AttributeModifier modifier = attribute.getModifier(ID);
        if (modifier == null) {
            return;
        }
        double absorption = Math.max(0.0D, entity.getAbsorptionAmount());
        if (absorption < modifier.amount()) {
            setExtra(attribute, absorption);
        }
    }

    /** 去掉本模组修饰符后的上限。修饰符会被摘下，调用方紧接着按新值加回 */
    private static double capOther(AttributeInstance attribute) {
        attribute.removeModifier(ID);
        return attribute.getValue();
    }

    private static double currentExtra(AttributeInstance attribute) {
        AttributeModifier modifier = attribute.getModifier(ID);
        return modifier == null ? 0.0D : modifier.amount();
    }

    private static void setExtra(AttributeInstance attribute, double extra) {
        attribute.removeModifier(ID);
        if (extra > 0.0D) {
            attribute.addPermanentModifier(new AttributeModifier(ID, extra, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
