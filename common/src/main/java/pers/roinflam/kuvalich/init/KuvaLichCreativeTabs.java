package pers.roinflam.kuvalich.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.item.module.weapon.*;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;

import java.util.function.Supplier;

/**
 * 创造模式标签页注册类（1.20.1版本）
 * Creative mode tabs registration class (1.20.1 version)
 *
 * 1.20.1引入了新的创造标签页系统
 * 1.20.1 introduced new creative tab system
 */
public class KuvaLichCreativeTabs {

    private static Supplier<CreativeModeTab> register(String name, Supplier<CreativeModeTab> factory) {
        return Services.registry().register(Registries.CREATIVE_MODE_TAB, name, factory);
    }

    public static void init() {
    }

    /**
     * 赤毒玄骸标签页
     * Kuva Lich Creative Tab
     */
    public static final Supplier<CreativeModeTab> KUVA_LICH_TAB = register("kuvalich_tab",
            () -> Services.registry().creativeTab()
                    .title(Component.translatable("itemGroup.kuvalich_tab"))
                    .icon(() -> new ItemStack(KuvaLichItems.KUVA.get()))
                    .displayItems((parameters, output) -> {
                        // ========== 冒险指南 / Guidebook ==========
                        output.accept(KuvaLichItems.KUVALICH_GUIDE.get());

                        // ========== 安魂卡 / Requiem Cards ==========
                        output.accept(KuvaLichItems.FASS_CARD.get());
                        output.accept(KuvaLichItems.JAHU_CARD.get());
                        output.accept(KuvaLichItems.KHRA_CARD.get());
                        output.accept(KuvaLichItems.LOHK_CARD.get());
                        output.accept(KuvaLichItems.NETRA_CARD.get());
                        output.accept(KuvaLichItems.RIS_CARD.get());
                        output.accept(KuvaLichItems.VOME_CARD.get());
                        output.accept(KuvaLichItems.XATA_CARD.get());
                        output.accept(KuvaLichItems.OULL_CARD.get());

                        // ========== 基础物品 / Basic Items ==========
                        output.accept(KuvaLichItems.KUVA.get());
                        output.accept(KuvaLichItems.REQUIEM_GEM.get());
                        output.accept(KuvaLichItems.REQUIEM_RIDDLE.get());
                        output.accept(KuvaLichItems.REQUIEM_ULTIMATUM.get());
                        output.accept(KuvaLichItems.LICH_RELIQUARY.get());
                        output.accept(KuvaLichItems.RIVEN_SLIVER.get());
                        output.accept(KuvaLichItems.ENDO.get());
                        for (pers.roinflam.kuvalich.ephemera.EphemeraType type
                                : pers.roinflam.kuvalich.ephemera.EphemeraType.all()) {
                            output.accept(pers.roinflam.kuvalich.ephemera.EphemeraItem.create(type,
                                    pers.roinflam.kuvalich.ephemera.EphemeraType.DEFAULT_ELEMENT, ""));
                        }

                        // ========== 赤毒武器 / Kuva Weapons ==========
                        // 使用KuvaWeapon.getItem生成带属性的武器实例
                        int minLevel = ModConfig.KUVA_LICH.baseMinimumLevel.get();
                        int maxLevel = ModConfig.KUVA_LICH.baseMaximumLevel.get();

                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.KUVA_SHILDEG.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.KUVA_GHOULSAW.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.PENNANT.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.GUANDAO_PRIME.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.PARACESIS.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.ARCA_TITRON.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.REAPER_PRIME.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.VITRICA.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.GRAM_PRIME.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.SANCTI_MAGISTAR.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.DESTREZA_PRIME.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.PRISMA_VERITUX.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.MACHETE.get(), minLevel, maxLevel));
                        output.accept(KuvaWeaponUtil.getItem(KuvaLichItems.CAUSTACYST.get(), minLevel, maxLevel));
                        KuvaArmory.creativeEntries(output::accept);

                        // ========== 方块 / Blocks ==========
                        output.accept(KuvaLichBlocks.REQUIEM_ORE.get());
                        output.accept(KuvaLichBlocks.EXPERIENCE_ORE.get());
                        output.accept(KuvaLichBlocks.REQUIEM_GATE.get());
                        output.accept(KuvaLichBlocks.REQUIEM_RECAST.get());
                        output.accept(KuvaLichBlocks.REQUIEM_EVOLVE.get());
                        output.accept(KuvaLichBlocks.REQUIEM_WEAPON_TABLE.get());
                        output.accept(KuvaLichBlocks.REQUIEM_WARFRAME_TABLE.get());
                        output.accept(KuvaLichItems.FORMA.get());
                        output.accept(KuvaLichItems.SHADOW_FORMA.get());

                        // ========== 武器模组 / Item Modules ==========
                        WeaponCommonModule.registerCreativeTabItems(output);
                        WeaponUncommonModule.registerCreativeTabItems(output);
                        WeaponRareModule.registerCreativeTabItems(output);
                        WeaponPrimeModule.registerCreativeTabItems(output);
                        WeaponRivenModule.registerCreativeTabItems(output);

                        // ========== 战甲模组 / Warframe Modules ==========
                        WarframeCommonModule.registerCreativeTabItems(output);
                        WarframeUncommonModule.registerCreativeTabItems(output);
                        WarframeRareModule.registerCreativeTabItems(output);
                        WarframePrimeModule.registerCreativeTabItems(output);
                        WarframeRivenModule.registerCreativeTabItems(output);
                    })
                    .build());
}