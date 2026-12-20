package pers.roinflam.kuvalich.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import pers.roinflam.kuvalich.item.*;
import pers.roinflam.kuvalich.item.card.*;
import pers.roinflam.kuvalich.item.module.weapon.*;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.item.weapon.*;
import pers.roinflam.kuvalich.platform.PlatformRegistry;
import pers.roinflam.kuvalich.platform.Services;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 赤毒玄骸物品注册类（1.20.1完整版）
 * Kuva Lich Items Registration (1.20.1 complete version)
 */
public class KuvaLichItems {

    static <T extends Item> Supplier<T> register(String name, Supplier<T> factory) {
        return Services.registry().register(Registries.ITEM, name, factory);
    }

    public static void init() {
    }

    /**
     * 赤毒武器列表（用于随机生成）
     * Kuva weapons list (for random generation)
     */
    public static final List<Item> KUVA_WEAPONS = new ArrayList<>();

    // ==================== 安魂卡片 / Requiem Cards ====================

    public static final Supplier<Item> KHRA_CARD = register("khra",
            () -> new KHRA(new Item.Properties()));

    public static final Supplier<Item> JAHU_CARD = register("jahu",
            () -> new JAHU(new Item.Properties()));

    public static final Supplier<Item> FASS_CARD = register("fass",
            () -> new FASS(new Item.Properties()));

    public static final Supplier<Item> LOHK_CARD = register("lohk",
            () -> new LOHK(new Item.Properties()));

    public static final Supplier<Item> NETRA_CARD = register("netra",
            () -> new NETRA(new Item.Properties()));

    public static final Supplier<Item> VOME_CARD = register("vome",
            () -> new VOME(new Item.Properties()));

    public static final Supplier<Item> XATA_CARD = register("xata",
            () -> new XATA(new Item.Properties()));

    public static final Supplier<Item> RIS_CARD = register("ris",
            () -> new RIS(new Item.Properties()));

    /** 万能卡：不在下面 0~7 的随机池里，只靠处决失败时掉 */
    public static final Supplier<Item> OULL_CARD = register("oull",
            () -> new OULL(new Item.Properties()));

    /**
     * 根据ID获取安魂卡片
     * Get requiem card by ID
     *
     * @param id 卡片ID (0-8，8 是 Oull)
     * @return 对应的安魂卡片
     */
    public static Item getRequiemCard(int id) {
        switch (id) {
            case 0: return KHRA_CARD.get();
            case 1: return JAHU_CARD.get();
            case 2: return FASS_CARD.get();
            case 3: return LOHK_CARD.get();
            case 4: return NETRA_CARD.get();
            case 5: return VOME_CARD.get();
            case 6: return XATA_CARD.get();
            case 7: return RIS_CARD.get();
            case OULL.ID: return OULL_CARD.get();
            default: return KHRA_CARD.get();
        }
    }

    // ==================== 赤毒武器 / Kuva Weapons ====================

    public static final Supplier<Item> KUVA_SHILDEG = register("kuva_shildeg",
            () -> {
                Item weapon = new KuvaShildeg(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> KUVA_GHOULSAW = register("kuva_ghoulsaw",
            () -> new KuvaGhoulsaw(new Item.Properties()));

    public static final Supplier<Item> PENNANT = register("pennant",
            () -> {
                Item weapon = new Pennant(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> GUANDAO_PRIME = register("guandao_prime",
            () -> {
                Item weapon = new GuandaoPrime(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> PARACESIS = register("paracesis",
            () -> {
                Item weapon = new Paracesis(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> ARCA_TITRON = register("arca_titron",
            () -> {
                Item weapon = new ArcaTitron(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> REAPER_PRIME = register("reaper_prime",
            () -> {
                Item weapon = new ReaperPrime(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> VITRICA = register("vitrica",
            () -> {
                Item weapon = new Vitrica(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> GRAM_PRIME = register("gram_prime",
            () -> {
                Item weapon = new GramPrime(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> SANCTI_MAGISTAR = register("sancti_magistar",
            () -> {
                Item weapon = new SanctiMagistar(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> DESTREZA_PRIME = register("destreza_prime",
            () -> {
                Item weapon = new DestrezaPrime(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> PRISMA_VERITUX = register("prisma_veritux",
            () -> {
                Item weapon = new PrismaVeritux(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> MACHETE = register("machete",
            () -> {
                Item weapon = new Machete(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    public static final Supplier<Item> CAUSTACYST = register("caustacyst",
            () -> {
                Item weapon = new Caustacyst(new Item.Properties());
                KUVA_WEAPONS.add(weapon);
                return weapon;
            });

    // ==================== 材料物品 / Material Items ====================

    public static final Supplier<Item> REQUIEM_GEM = register("requiem_gem",
            () -> new RequiemGem(new Item.Properties()));

    public static final Supplier<Item> REQUIEM_RIDDLE = register("requiem_riddle",
            () -> new RequiemRiddle(new Item.Properties()));

    public static final Supplier<Item> REQUIEM_ULTIMATUM = register("requiem_ultimatum",
            () -> new RequiemUltimatum(new Item.Properties()));

    public static final Supplier<Item> LICH_RELIQUARY = register("lich_reliquary",
            () -> new LichReliquary(new Item.Properties()));

    public static final Supplier<Item> KUVA = register("kuva",
            () -> Services.registry().geoItem(PlatformRegistry.GeoItem.KUVA, new Item.Properties()));

    public static final Supplier<Item> RIVEN_SLIVER = register("riven_sliver",
            () -> Services.registry().geoItem(PlatformRegistry.GeoItem.RIVEN_SLIVER, new Item.Properties()));

    // ==================== 武器模组 / Item Modules ====================

    public static final Supplier<Item> ITEM_COMMON_MODULE = register("item_common_module",
            () -> new WeaponCommonModule(new Item.Properties()));

    public static final Supplier<Item> ITEM_UNCOMMON_MODULE = register("item_uncommon_module",
            () -> new WeaponUncommonModule(new Item.Properties()));

    public static final Supplier<Item> ITEM_RARE_MODULE = register("item_rare_module",
            () -> new WeaponRareModule(new Item.Properties()));

    public static final Supplier<Item> ITEM_PRIME_MODULE = register("item_prime_module",
            () -> new WeaponPrimeModule(new Item.Properties()));

    public static final Supplier<Item> ITEM_RIVEN_MODULE = register("item_riven_module",
            () -> new WeaponRivenModule(new Item.Properties()));

    // ==================== 战甲模组 / Warframe Modules ====================

    public static final Supplier<Item> WARFRAME_COMMON_MODULE = register("warframe_common_module",
            () -> new WarframeCommonModule(new Item.Properties()));

    public static final Supplier<Item> WARFRAME_UNCOMMON_MODULE = register("warframe_uncommon_module",
            () -> new WarframeUncommonModule(new Item.Properties()));

    public static final Supplier<Item> WARFRAME_RARE_MODULE = register("warframe_rare_module",
            () -> new WarframeRareModule(new Item.Properties()));

    public static final Supplier<Item> WARFRAME_PRIME_MODULE = register("warframe_prime_module",
            () -> new WarframePrimeModule(new Item.Properties()));

    public static final Supplier<Item> WARFRAME_RIVEN_MODULE = register("warframe_riven_module",
            () -> new WarframeRivenModule(new Item.Properties()));

    /**
     * 赤毒奴仆刷怪蛋
     * Kuva Slave Spawn Egg
     *
     * 颜色：主色 0x8B0000 (深红，红甲), 次色 0x35363F (枪灰，连体服)
     */
    public static final Supplier<Item> KUVA_SLAVE_SPAWN_EGG = register("kuva_slave_spawn_egg",
            () -> Services.registry().spawnEgg(
                    KuvaLichEntities.KUVA_SLAVE,
                    0x8B0000,  // 主色：深红色
                    0x35363F,  // 次色：枪灰色
                    new Item.Properties()
            ));

    /**
     * 赤毒玄骸刷怪蛋
     * Kuva Master Spawn Egg
     *
     * 颜色：主色 0x3D3B4B (暗钢), 次色 0xC09846 (旧金)
     */
    public static final Supplier<Item> KUVA_MASTER_SPAWN_EGG = register("kuva_master_spawn_egg",
            () -> Services.registry().spawnEgg(
                    KuvaLichEntities.KUVA_MASTER,
                    0x3D3B4B,  // 主色：暗钢
                    0xC09846,  // 次色：旧金
                    new Item.Properties()
            ));

    /**
     * 赤毒幼体刷怪蛋。蛋孵出来的幼体没有主人，谁打倒谁处决（自己还没有玄骸才行）
     * Kuva Larvling Spawn Egg
     *
     * 颜色：主色 0x6E1A22（暗赤），次色 0xC9B79C（骨白）
     */
    public static final Supplier<Item> KUVA_LARVLING_SPAWN_EGG = register("kuva_larvling_spawn_egg",
            () -> Services.registry().spawnEgg(
                    KuvaLichEntities.KUVA_LARVLING,
                    0xBEB09A,  // 主色：灰沙（兜帽）
                    0xC41A36,  // 次色：赤毒红（晶体）
                    new Item.Properties()
            ));

    public static final Supplier<Item> FORMA = register("forma",
            () -> new Forma(new Item.Properties()));

    // 暗影塑形块：无视锁定洗面板并解锁；无配方，仅创造模式获取
    public static final Supplier<Item> SHADOW_FORMA = register("shadow_forma",
            () -> new pers.roinflam.kuvalich.item.ShadowForma(new Item.Properties()));

    // 内融核心（模组等级升级消耗品）/ Endo (Module level upgrade material)
    public static final Supplier<Item> ENDO = register("endo",
            () -> new pers.roinflam.kuvalich.item.Endo(new Item.Properties()));

    // 冒险指南：右键打开自带指南界面（取代帕秋莉教程书；注册名沿用旧书的模型/贴图名 kuvalich_guide）
    public static final Supplier<Item> KUVALICH_GUIDE = register("kuvalich_guide",
            () -> new pers.roinflam.kuvalich.item.GuideBook(new Item.Properties()));

    // 幻纹：款式在 NBT 里，没有配方
    public static final Supplier<Item> EPHEMERA = register("ephemera",
            () -> new pers.roinflam.kuvalich.ephemera.EphemeraItem(new Item.Properties()));
}