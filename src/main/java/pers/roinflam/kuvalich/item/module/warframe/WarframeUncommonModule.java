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
 * 白银级战甲模组（1.20.1版本）
 * Uncommon (Sliver) tier warframe module (1.20.1 version)
 */
public class WarframeUncommonModule extends AbstractWarframeModule {

    public static volatile List<ItemStack> itemStackList = new ArrayList<>();
    private static boolean isInitialized = false;

    public WarframeUncommonModule(Properties properties) {
        super(properties);
    }

    public static ItemStack getRandomModule() {
        ItemStack itemStack = new ItemStack(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get());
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

        // 冲刺
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.rush", "rush",
                new Object[]{"sprintSpeed", 0.3001f});

        // 占卜师契约
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.augur_accord", "augur_accord",
                new Object[]{"shield", 0.7001f});

        // 快速充能
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.fast_deflection", "fast_deflection",
                new Object[]{"shieldRecoveryRate", 0.9001f, "shieldRecoveryDelay", -0.45001f});

        // 角斗士决心
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.gladiator_resolve", "gladiator_resolve",
                new Object[]{"health", 0.4001f});

        // 肉食甲壳
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.carnis_carapace", "carnis_carapace",
                new Object[]{"armor", 1.1001f, "health", 0.4001f});

        // 巨岩甲壳
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.saxum_carapace", "saxum_carapace",
                new Object[]{"armor", 1.1001f, "health", 0.4001f});

        // 挖掘之手
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.digging_hand", "digging_hand",
                new Object[]{"reachDistance", 0.3001f});

        // 挖掘之力 ★ 已调整：0.6001f → 0.3001f
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.digging_power", "digging_power",
                new Object[]{"diggingSpeed", 0.3001f},
                "digging_speed");

        // 复苏者
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.rejuvenator", "rejuvenator",
                new Object[]{"responseRate", 1.0001f, "health", -0.5001f});

        // 宝藏盗贼
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.treasure_thief", "treasure_thief",
                new Object[]{"itemDropMultiplier", 0.9001f, "health", -0.6001f, "shield", -1.2001f},
                "item_drop_multiplier");

        // 矿脉共鸣 —— 银卡：挖矿倍率中段，代价是护盾
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.vein_resonance", "vein_resonance",
                new Object[]{"oreDropMultiplier", 0.2251f, "shield", -0.6001f},
                "ore_drop_multiplier");

        // 坚守阵地
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.stand_your_ground", "stand_your_ground",
                new Object[]{"health", 0.9001f, "armor", 0.6001f, "knockbackResistance", 0.4501f, "sprintSpeed", -0.3001f});

        // 雅典娜
        ModuleRegistryHelper.register(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), null, itemStackList,
                "kuvaweapon.warframe_module.athena", "redirection",
                new Object[]{"health", 1.2001f, "armor", 0.9001f, "responseRate", 0.6001f, "shieldRecoveryRate", -0.9001f, "shieldRecoveryDelay", -0.9001f});

        // 填完才发布：读者要么看到旧表，要么看到完整的新表。
        WarframeUncommonModule.itemStackList = itemStackList;
    }

    public static void registerCreativeTabItems(CreativeTabs.Output output) {
        if (itemStackList.isEmpty()) {
            initializeModuleList();
        }

        List<ItemStack> items = new ArrayList<>();
        items.add(getRandomModule());
        items.addAll(itemStackList);
        CustomModuleManager.getInstance().addCustomWarframeModulesToCreativeTab(items, EnumRarity.UNCOMMON);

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
            CustomModuleManager.getInstance().addCustomWarframeModulesToRandomList(availableModules, EnumRarity.UNCOMMON);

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
        return EnumRarity.UNCOMMON;
    }

    @Override
    public boolean isWarframe() {
        return true;
    }
}
