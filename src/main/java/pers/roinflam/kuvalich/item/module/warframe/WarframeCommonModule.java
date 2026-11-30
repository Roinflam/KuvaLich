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
 * 青铜级战甲模组（1.20.1版本）
 * Common (Bronze) tier warframe module (1.20.1 version)
 */
public class WarframeCommonModule extends AbstractWarframeModule {

    public static volatile List<ItemStack> itemStackList = new ArrayList<>();
    private static boolean isInitialized = false;

    public WarframeCommonModule(Properties properties) {
        super(properties);
    }

    public static ItemStack getRandomModule() {
        ItemStack itemStack = new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get());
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

        // 生命力
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.vitality", "vitality",
                new Object[]{"health", 1.0001f});

        // 蓄能重划
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.redirection", "redirection",
                new Object[]{"shield", 1.0001f});

        // 钢铁纤维
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.steel_fiber", "steel_fiber",
                new Object[]{"armor", 1.0001f});

        // 火焰抵抗
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.flame_repellent", "flame_repellent",
                new Object[]{"fireProtection", 0.6001f});

        // 避雷针
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.lightning_rod", "lightning_rod",
                new Object[]{"electricProtection", 0.6001f});

        // 义警活力
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.vigilante_vigor", "vigilante_vigor",
                new Object[]{"shieldRecoveryRate", 0.6001f, "shieldRecoveryDelay", -0.3001f});

        // 角斗士圣盾
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.gladiator_aegis", "gladiator_aegis",
                new Object[]{"armor", 0.4001f});

        // 激励
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.inspire", "inspire",
                new Object[]{"responseRate", 0.6001f});

        // 狂野
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.wild", "wild",
                new Object[]{"health", 2.0001f, "shield", -2.0001f});

        // 充能护甲
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.charged_armor", "charged_armor",
                new Object[]{"shield", 1.0001f, "shieldRecoveryRate", 1.0001f, "armor", -2.00001f});

        // 重甲
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.plated_armor", "plated_armor",
                new Object[]{"armor", 0.8001f, "sprintSpeed", -0.2001f});

        // 负重兽
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.beast_of_burden", "beast_of_burden",
                new Object[]{"reachDistance", 0.3001f, "diggingSpeed", 0.6001f, "health", -0.6001f});

        // 白骨
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.bones", "bones",
                new Object[]{"armor", 1.2001f, "health", -0.4001f});

        // 马利万 - 战利品掉落倍率削弱（平衡调整：青铜不应超过Prime品质的密藏猎人90%）
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.maliwan", "maliwan",
                new Object[]{"itemDropMultiplier", 0.6001f, "reachDistance", -0.3001f, "diggingSpeed", -0.6001f},
                "item_drop_multiplier");

        // 矿工直觉 —— 铜卡：挖矿倍率入门值，代价是挖得慢
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.miner_instinct", "miner_instinct",
                new Object[]{"oreDropMultiplier", 0.1501f, "diggingSpeed", -0.4001f},
                "ore_drop_multiplier");

        // 跃动信号
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.mobilize", "mobilize",
                new Object[]{"jumpBoost", 2.0001f});

        // 飞行员
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.aviator", "aviator",
                new Object[]{"fallProtection", 0.4001f});

        // 填完才发布：读者要么看到旧表，要么看到完整的新表。
        WarframeCommonModule.itemStackList = itemStackList;
    }

    public static void registerCreativeTabItems(CreativeTabs.Output output) {
        if (itemStackList.isEmpty()) {
            initializeModuleList();
        }

        List<ItemStack> items = new ArrayList<>();
        items.add(getRandomModule());
        items.addAll(itemStackList);
        CustomModuleManager.getInstance().addCustomWarframeModulesToCreativeTab(items, EnumRarity.COMMON);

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
            CustomModuleManager.getInstance().addCustomWarframeModulesToRandomList(availableModules, EnumRarity.COMMON);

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
        return EnumRarity.COMMON;
    }

    @Override
    public boolean isWarframe() {
        return true;
    }
}