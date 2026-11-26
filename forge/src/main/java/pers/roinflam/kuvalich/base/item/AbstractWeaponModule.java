package pers.roinflam.kuvalich.base.item;

import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.item.module.weapon.*;

import javax.annotation.Nonnull;
import java.util.*;

/**
 * 武器模组基类（1.20.1版本）
 * Weapon Module Base Class
 *
 * 属性词条根据等级动态缩放显示
 * 满级不显示等级Tooltip
 * 裂罅在安魂之融中显示洗卡费用（倾向+次数双维度）
 * 升级费用根据品质缩放（铜25%/银50%/金75%/Prime&裂罅100%）
 *
 * 第三批新词条：true_bullet（真实伤害）、gun_loot_drop（枪械战利品掉落，TACZ 专属），
 *    execute_threshold（收集者阈值）、purge_buff（净化驱散）、execute_chance（致命斩首，通用）。
 *    其中 execute_chance 数值极小（如 0.01%），显示时保留小数避免取整为 0%。
 *
 * <p>显示取整修正：百分比显示由 {@code (int) (x * 100)} 改为
 * {@code (int) Math.round(x * 100)}。
 * 原写法是向零截断，而 float 无法精确表示 0.9 / 0.7 / 0.35 这类十进制小数
 * （0.9f 的真实值是 0.89999997615814209），乘 100 后截断会掉一位，
 * 把 90% 显示成 89%、35% 显示成 34%。
 * 模组定义里普遍存在的 {@code 0.90001F} 这类"多余尾数"正是为绕开此问题而加的补丁，
 * 根因修掉之后那些尾数即可清理为整洁的 {@code 0.9F}。</p>
 */
public abstract class AbstractWeaponModule extends AbstractModule {

    public static final Set<String> ITEM_ATTRIBUTE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "meleeDamage", "remoteDamage", "arrowDamage", "projectileDamage", "magicDamage",
                    "multishot", "attackSpeed", "attackRange", "triggerChance",
                    "meleeCriticalStrikeProbability", "meleeCriticalStrikeMultiplier",
                    "remoteCriticalStrikeProbability", "remoteCriticalStrikeMultiplier",
                    "bane_of_undefined", "bane_of_undead", "bane_of_arthropod", "bane_of_illager",
                    "fire", "ice", "poison", "electricity", "firing_rate", "triggerTime",
                    "slash", "puncture", "impact", "dashMeleeCriticalStrikeProbability",
                    "dashAttackRange", "dashTriggerChance", "baseDamageWhenNotCriticalStrike",
                    "bursting_radius",
                    "gas", "radiation", "magnetic", "corrosion", "explosion", "virus",
                    "killStackBaseDamage", "killStackMultishot", "killStackMeleeCriticalMultiplier",
                    "killStackTriggerChance", "killStackAttackRange", "killStackAttackSpeed",
                    "killStackBurstingRadius", "killStackFiringRate",
                    "reload_speed", "magazine_size", "projectile_speed", "recoil_reduction",
                    "gun_damage", "headshot_damage", "aim_time", "accuracy",
                    "true_bullet", "gun_loot_drop", "execute_threshold", "purge_buff", "execute_chance"
            ))
    );

    public AbstractWeaponModule(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public boolean isWarframe() {
        return false;
    }

    public static int getMaxStacksForAttribute(String attributeKey) {
        switch (attributeKey) {
            case "killStackBaseDamage": return ModConfig.KUVA_LICH.maxStacksBaseDamage.get();
            case "killStackMultishot": return ModConfig.KUVA_LICH.maxStacksMultishot.get();
            case "killStackMeleeCriticalMultiplier": return ModConfig.KUVA_LICH.maxStacksMeleeCritMult.get();
            case "killStackTriggerChance": return ModConfig.KUVA_LICH.maxStacksTriggerChance.get();
            case "killStackAttackRange": return ModConfig.KUVA_LICH.maxStacksAttackRange.get();
            case "killStackAttackSpeed": return ModConfig.KUVA_LICH.maxStacksAttackSpeed.get();
            case "killStackBurstingRadius": return ModConfig.KUVA_LICH.maxStacksBurstingRadius.get();
            case "killStackFiringRate": return ModConfig.KUVA_LICH.maxStacksFiringRate.get();
            default: return 0;
        }
    }
}
