package pers.roinflam.kuvalich.item.module.warframe;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;

import pers.roinflam.kuvalich.base.item.AbstractWeaponModule;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.base.item.AbstractWarframeModule;
import pers.roinflam.kuvalich.config.custom.CustomModuleManager;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.utils.ModuleRegistryHelper;
import pers.roinflam.kuvalich.utils.RandomUtil;

import java.util.ArrayList;
import java.util.List;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import net.minecraft.util.EnumActionResult;

/**
 * Prime级战甲模组（1.20.1版本）
 * Prime (Epic) tier warframe module (1.20.1 version)
 */
public class WarframePrimeModule extends AbstractWarframeModule {

    public static volatile List<ItemStack> itemStackList = new ArrayList<>();
    private static boolean isInitialized = false;

    public WarframePrimeModule(Properties properties) {
        super(properties);
    }

    public static ItemStack getRandomModule() {
        ItemStack itemStack = new ItemStack(KuvaLichItems.WARFRAME_PRIME_MODULE.get());
        KuvaItemData.setName(itemStack, pers.roinflam.kuvalich.mc112.text.Component.translatable("kuvaweapon.warframe_type_random.name"));
        AbstractModule.setRandom(itemStack, true);
        return itemStack;
    }

    private static synchronized void ensureInitialized() {
        if (!isInitialized) {
            initializeModuleList();
            isInitialized = true;
        }
    }

    /**
     * 配置热重载后丢掉已构建的原型池，下一次访问时按新配置重建。
     *
     * <p>模组原型里烧进了 {@code moduleAttributeMultiplier} /
     * {@code keyAttributeMultiplier} 两条配置以及 {@code disabledModuleTypes} 的取舍
     * （见 {@code ModuleRegistryHelper#register}），不重建的话改完配置要重启才生效。</p>
     *
     * <p>只翻标志位、不在这里重建：重建要跑完整张表（几十到上百个 register），
     * 而本方法是被 Forge 的配置监视线程调用的，不该在那上面做重活；
     * 等真正有人取模组时再走 {@code ensureInitialized()}。</p>
     *
     * <p>同时把静态表换成一张新的空表：图鉴（{@code ModuleCodexData})与
     * {@code registerCreativeTabItems} 都是用 {@code itemStackList.isEmpty()} 做守卫的，
     * 换成空表才能让那些守卫重新触发。</p>
     */
    public static synchronized void invalidateModuleList() {
        isInitialized = false;
        itemStackList = new ArrayList<>();
    }

    private static void initializeModuleList() {
        // 这个局部变量刻意与静态字段同名：下面所有 register 调用填的都是它，
        //    填完之后在方法末尾一次性换掉静态字段的引用。
        //
        //    不能就地 clear() 再填：配置热重载后本方法会被再次调用，
        //    而图鉴界面与创造栏都是直接读这个 public 静态表的，
        //    就地清空再慢慢填会让它们看到半成品。
        //    换引用则让旧表对读者保持完整，字段已声明 volatile 保证可见性。
        List<ItemStack> itemStackList = new ArrayList<>();

        // 生命力Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.vitality_prime", "vitality",
                new Object[]{"health", 1.8001f});

        // 蓄能重划Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.redirection_prime", "redirection",
                new Object[]{"shield", 1.8001f});

        // 钢铁纤维Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.steel_fiber_prime", "steel_fiber",
                new Object[]{"armor", 1.8001f});

        // 活力Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.vigor_prime", "vigor",
                new Object[]{"shield", 0.7501f, "health", 0.7501f});

        // 激励Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.inspire_prime", "inspire",
                new Object[]{"responseRate", 0.9001f});

        // 稳如泰山Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.sure_footed_prime", "sure_footed",
                new Object[]{"knockbackResistance", 1.0001f});

        // 密藏猎人Prime
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.treasure_hunter_prime", "treasure_hunter",
                new Object[]{"itemDropMultiplier", 0.9001f},
                "item_drop_multiplier");

        // 星髓钻探 Prime —— 挖矿倍率上限档，无负面
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.astral_drill_prime", "astral_drill_prime",
                new Object[]{"oreDropMultiplier", 0.4501f},
                "ore_drop_multiplier");

        // 超频Prime ★ 冲刺速度 0.4501f → 0.2501f
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.overclock_prime", "overclock",
                new Object[]{"sprintSpeed", 0.2501f, "shieldRecoveryRate", 0.9001f, "shield", -0.9001f});

        // 充能护甲Prime ★ 护盾恢复速率 1.4001f → 1.0001f
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.charged_armor_prime", "charged_armor",
                new Object[]{"shield", 1.4001f, "shieldRecoveryRate", 1.0001f, "armor", -2.0001f});

        // 宝藏盗贼Prime ★ 掉落倍率 1.2001f → 1.0001f
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.treasure_thief_prime", "treasure_thief",
                new Object[]{"itemDropMultiplier", 1.0001f, "health", -0.6001f, "shield", -1.2001f},
                "item_drop_multiplier");

        // 执刑官 生命力
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_vitality", "vitality",
                new Object[]{"health", 1.0001f, "killStackHealth", 0.08501f});

        // 执刑官 蓄能重划
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_redirection", "redirection",
                new Object[]{"shield", 1.0001f, "killStackShield", 0.04001f, "killStackShieldRecoveryRate", 0.02501f});

        // 执刑官 钢铁纤维
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_steel_fiber", "steel_fiber",
                new Object[]{"armor", 1.0001f, "killStackArmor", 0.08501f});

        // 执刑官 冲刺
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_rush", "rush",
                new Object[]{"sprintSpeed", 0.3001f, "killStackSprintSpeed", 0.02501f});

        // 执刑官 活力
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_vigor", "vigor",
                new Object[]{"shield", 0.5001f, "health", 0.5001f, "killStackShield", 0.03251f, "killStackHealth", 0.03251f});

        // 执刑官 快速充能
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_fast_deflection", "fast_deflection",
                new Object[]{"shieldRecoveryRate", 0.9001f, "shieldRecoveryDelay", -0.4501f, "killStackShieldRecoveryRate", 0.02501f, "killStackShieldRecoveryDelay", -0.02001f});

        // 执刑官 火焰防护
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_flame_repellent", "flame_repellent",
                new Object[]{"fireProtection", 0.6001f, "killStackFireProtection", 0.02501f});

        // 执刑官 避雷针
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_lightning_rod", "lightning_rod",
                new Object[]{"electricProtection", 0.6001f, "killStackElectricProtection", 0.02501f});

        // 执刑官 情同手足
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_deep_friendship", "deep_friendship",
                new Object[]{"homologousProtection", 0.3001f, "killStackHomologousProtection", 0.03001f});

        // 执刑官 密藏猎人
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_treasure_hunter", "treasure_hunter",
                new Object[]{"itemDropMultiplier", 0.6001f, "killStackItemDropMultiplier", 0.03501f},
                "item_drop_multiplier");

        // 执刑官 碎岩者之力
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_digging_power", "digging_power",
                new Object[]{"diggingSpeed", 0.6001f, "killStackDiggingSpeed", 0.02501f},
                "digging_speed");

        // 执刑官 返老还童
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.executioner_rejuvenation", "rejuvenation",
                new Object[]{"health", 0.3001f, "shield", 0.3001f, "responseRate", 0.3001f, "shieldRecoveryRate", 0.3001f, "killStackHealth", 0.02001f, "killStackShield", 0.02001f, "killStackResponseRate", 0.02001f, "killStackShieldRecoveryRate", 0.02001f});

        // 填完才发布：读者要么看到旧表，要么看到完整的新表。
        WarframePrimeModule.itemStackList = itemStackList;
    }

    public static void registerCreativeTabItems(CreativeTabs.Output output) {
        if (itemStackList.isEmpty()) {
            initializeModuleList();
        }

        List<ItemStack> items = new ArrayList<>();
        items.add(getRandomModule());
        items.addAll(itemStackList);
        CustomModuleManager.getInstance().addCustomWarframeModulesToCreativeTab(items, EnumRarity.EPIC);

        // 创造模式模组默认满级
        if (ModuleLevelHelper.isLevelSystemEnabled()) {
            for (ItemStack stack : items) {
                if (!AbstractModule.isRandom(stack)) {
                    ModuleLevelHelper.setModuleLevel(stack, ModuleLevelHelper.getMaxLevel());
                }
            }
        }

        items.forEach(output::accept);
    }

    @Override
    public ActionResult<ItemStack> use(World level, EntityPlayer player, EnumHand hand) {
        ItemStack itemstack = player.getHeldItem(hand);
        if (!level.isClientSide() && AbstractWeaponModule.isRandom(itemstack) && hand.equals(EnumHand.MAIN_HAND)) {
            ensureInitialized();
            List<ItemStack> availableModules = ModuleRegistryHelper.filterDisabled(itemStackList);
            CustomModuleManager.getInstance().addCustomWarframeModulesToRandomList(availableModules, EnumRarity.EPIC);

            if (availableModules.isEmpty()) {
                return ActionResult.newResult(EnumActionResult.FAIL, itemstack);
            }

            ItemStack module = availableModules.get(RandomUtil.getInt(0, availableModules.size() - 1)).copy();

// 模组等级系统：赋予揭示等级
            ModuleLevelHelper.applyRevealLevel(module, player);
            EntityItem entityItem = new EntityItem(level, player.getX(), player.getY(), player.getZ(), module);
            level.spawnEntity(entityItem);
            player.setHeldItem(hand, ItemStack.EMPTY);
            return ActionResult.newResult(EnumActionResult.SUCCESS, itemstack);
        }
        return super.use(level, player, hand);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public boolean isWarframe() {
        return true;
    }
}
