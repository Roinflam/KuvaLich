package pers.roinflam.kuvalich.base.item;

import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.item.module.warframe.*;

import javax.annotation.Nonnull;
import java.util.*;

/**
 * 战甲模组基类（1.20.1版本）
 * Warframe Module Base Class
 *
 * 属性词条根据等级动态缩放显示
 * 满级不显示等级Tooltip
 * 裂罅在安魂之融中显示洗卡费用（倾向+次数双维度）
 * 升级费用根据品质缩放（铜25%/银50%/金75%/Prime&裂罅100%）
 *
 * <p>显示取整修正：百分比与固定值显示由向零截断改为 {@code Math.round}。
 * float 无法精确表示 0.9 / 0.7 / 0.35 这类十进制小数
 * （0.9f 的真实值是 0.89999997615814209），乘 100 后截断会掉一位，
 * 把 90% 显示成 89%。模组定义里的 {@code 0.90001F} 尾数即为绕开此问题的补丁，
 * 根因修掉后可以清理。</p>
 */
public abstract class AbstractWarframeModule extends AbstractModule {

    public static final Set<String> WARFRAME_ATTRIBUTE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "health", "shield", "armor", "sprintSpeed", "shieldRecoveryRate",
                    "shieldRecoveryDelay", "knockbackResistance", "fireProtection",
                    "electricProtection", "homologousProtection", "reachDistance",
                    "diggingSpeed", "responseRate", "itemDropMultiplier", "oreDropMultiplier",
                    "jumpBoost", "fallProtection",
                    "fixedHealth", "fixedShield", "fixedArmor",
                    "killStackHealth", "killStackShield", "killStackArmor", "killStackSprintSpeed",
                    "killStackShieldRecoveryRate", "killStackShieldRecoveryDelay",
                    "killStackFireProtection", "killStackElectricProtection",
                    "killStackHomologousProtection", "killStackResponseRate",
                    "killStackItemDropMultiplier", "killStackDiggingSpeed"
            ))
    );

    public AbstractWarframeModule(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public boolean isWarframe() {
        return true;
    }

    public static int getMaxStacksForAttribute(String attributeKey) {
        switch (attributeKey) {
            case "killStackHealth": return ModConfig.KUVA_LICH.maxStacksHealth.get();
            case "killStackShield": return ModConfig.KUVA_LICH.maxStacksShield.get();
            case "killStackArmor": return ModConfig.KUVA_LICH.maxStacksArmor.get();
            case "killStackSprintSpeed": return ModConfig.KUVA_LICH.maxStacksSprintSpeed.get();
            case "killStackShieldRecoveryRate": return ModConfig.KUVA_LICH.maxStacksShieldRecoveryRate.get();
            case "killStackShieldRecoveryDelay": return ModConfig.KUVA_LICH.maxStacksShieldRecoveryDelay.get();
            case "killStackFireProtection": return ModConfig.KUVA_LICH.maxStacksFireProtection.get();
            case "killStackElectricProtection": return ModConfig.KUVA_LICH.maxStacksElectricProtection.get();
            case "killStackHomologousProtection": return ModConfig.KUVA_LICH.maxStacksHomologousProtection.get();
            case "killStackResponseRate": return ModConfig.KUVA_LICH.maxStacksResponseRate.get();
            case "killStackItemDropMultiplier": return ModConfig.KUVA_LICH.maxStacksItemDropMultiplier.get();
            case "killStackDiggingSpeed": return ModConfig.KUVA_LICH.maxStacksDiggingSpeed.get();
            default: return 0;
        }
    }
}
