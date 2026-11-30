package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.nbt.NBTBase;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.util.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumHand;
import net.minecraft.util.DamageSource;
import net.minecraft.init.MobEffects;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.damage.MobType;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.KuvaEventBus;
import pers.roinflam.kuvalich.bus.event.BlockEvent;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichBlocks;
import pers.roinflam.kuvalich.init.KuvaLichEnchantments;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.item.module.warframe.WarframeRivenModule;
import pers.roinflam.kuvalich.item.module.weapon.WeaponRivenModule;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.nemesis.Finale;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.platform.TestPlatform;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import com.github.bsideup.jabel.Desugar;
import net.minecraftforge.common.util.Constants;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 逻辑值基准：物品、玩家数据、伤害结算表、实体与经验，写进 {@code kuvalich-logic/}。
 * 另外两件和存档有关：造一个「什么都有」的玩家存档给验收用的全套存档当底子；
 * 服务端目录下有 {@code kuvalich-saves-in/*.snbt}（玩家存档）时逐个读进来按逻辑值导出，再存一遍、读一遍，两次导出要相同。
 *
 * <p>Fabric 上顺带写玩家数据的原始金样（{@code KuvaLich} 那棵子树），格式照 Forge 的 {@code PlayerDataGoldenTests}。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LogicGoldenTests {

    private static final String ITEMS = "kl_logic_items";
    private static final String PLAYERS = "kl_logic_players";
    private static final String DAMAGE = "kl_logic_damage";
    private static final String ENTITIES = "kl_logic_entities";
    private static final String SAVES = "kl_logic_saves";
    private static final String GUIDE_FLAG = Reference.MOD_ID + ":guidebook_v2_given";
    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";

    private LogicGoldenTests() {
    }

    // ==================== 物品 ====================

    @GameTest(template = "empty", batch = ITEMS, timeoutTicks = 40)
    public static void itemLogic(GameTestHelper h) {
        pinModuleLevels();
        LogicText logic = new LogicText("ItemLogic");
        GoldenText raw = new GoldenText("ItemGolden");
        List<ResourceLocation> ids = Item.REGISTRY.getKeys().stream()
                .filter(id -> id.getResourceDomain().equals(Reference.MOD_ID)).sorted().collect(Compat.toList());
        logic.line("== 默认（" + ids.size() + " 种）");
        raw.line("== 默认（" + ids.size() + " 种）");
        for (ResourceLocation id : ids) {
            ItemStack s = new ItemStack(Item.REGISTRY.getObject(id));
            logic.line(LogicText.item(s));
            raw.line(GoldenText.stack(s));
        }
        logic.line("== 带数据");
        raw.line("== 带数据");
        for (ItemStack s : samples()) {
            logic.line(LogicText.item(s));
            raw.line(GoldenText.stack(s));
        }
        logic.write(h.getLevel().getMinecraftServer());
        raw.write(h.getLevel().getMinecraftServer());
        h.succeed();
    }

    /** 各类物品带上常见的数据；都不掷骰，跑几次都一样 */
    static List<ItemStack> samples() {
        List<ItemStack> out = new ArrayList<>();
        for (Item weapon : KuvaLichItems.KUVA_WEAPONS) {
            out.add(weapon(weapon, 60));
        }
        out.add(fullWeapon());
        out.add(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage", 1.2D, 3));
        out.add(module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach", "attackRange", 0.5D, 0));
        out.add(module(KuvaLichItems.ITEM_RARE_MODULE.get(), "true_steel", "meleeCriticalStrikeProbability", 0.8D, 10));
        out.add(module(KuvaLichItems.ITEM_PRIME_MODULE.get(), "primed_reach", "attackRange", 1.65D, 7));
        out.add(module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "vitality", "health", 0.4D, 5));
        out.add(module(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), "steel_fiber", "armor", 0.6D, 2));
        out.add(module(KuvaLichItems.WARFRAME_RARE_MODULE.get(), "redirection", "shield", 1.0D, 1));
        out.add(module(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), "primed_flow", "shieldRecoveryRate", 1.85D, 9));
        out.add(weaponRiven());
        out.add(warframeRiven());
        out.add(ephemera());
        for (int i = 0; i < 9; i++) {
            out.add(new ItemStack(KuvaLichItems.getRequiemCard(i)));
        }
        out.add(new ItemStack(KuvaLichItems.KUVA.get(), 37));
        out.add(new ItemStack(KuvaLichItems.ENDO.get(), 64));
        out.addAll(enchanted());
        out.add(named());
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantedBook.addEnchantment(book, new EnchantmentData(KuvaLichEnchantments.LETHAL.get(), 2));
        out.add(book);
        out.add(withUnknownModule());
        out.add(withUnknownEnchant(new ItemStack(Items.IRON_SWORD)));
        return out;
    }

    static ItemStack weapon(Item item, int level) {
        ItemStack s = new ItemStack(item);
        NBTTagCompound own = new NBTTagCompound();
        own.setInteger("Number", level);
        KuvaItemData.update(s, t -> t.setTag(Reference.MOD_ID, own));
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 1.1D);
        base.setDouble("criticalStrikeProbability", 0.3D);
        base.setDouble("criticalStrikeMultiplier", 2.5D);
        base.setDouble("triggerChance", 0.25D);
        KuvaItemData.update(s, t -> t.setTag(WEAPON_MODULES, base));
        return s;
    }

    /** 装满 8 张卡的格拉姆 Prime，写法照军械库写回（{@code modules} 列表，每格一个物品，空格写 air） */
    static ItemStack fullWeapon() {
        ItemStack s = weapon(KuvaLichItems.GRAM_PRIME.get(), 80);
        String[][] cards = {
                {"pressure_point", "meleeDamage"}, {"reach", "attackRange"},
                {"true_steel", "meleeCriticalStrikeProbability"}, {"organ_shatter", "meleeCriticalStrikeMultiplier"},
                {"fury", "attackSpeed"}, {"heated_charge", "heat"}, {"north_wind", "cold"}, {"shocking_touch", "electricity"}
        };
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < cards.length; i++) {
            ItemStack m = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), cards[i][0], cards[i][1], 0.1D * (i + 1), i);
            list.appendTag(KuvaStackIO.save(m));
        }
        KuvaItemData.updateSub(s, WEAPON_MODULES, b -> b.setTag("modules", list));
        return s;
    }

    static ItemStack module(Item item, String type, String attribute, double value, int level) {
        ItemStack s = new ItemStack(item);
        AbstractModule.setType(s, type);
        AbstractModule.addAttributes(s, attribute, value);
        if (level > 0) {
            ModuleLevelHelper.setModuleLevel(s, level);
        }
        return s;
    }

    static ItemStack weaponRiven() {
        ItemStack s = new ItemStack(KuvaLichItems.ITEM_RIVEN_MODULE.get());
        AbstractModule.setType(s, WeaponRivenModule.RIVEN_TYPE);
        AbstractModule.addAttributes(s, "meleeDamage", 1.35D);
        AbstractModule.addAttributes(s, "meleeCriticalStrikeProbability", 0.9D);
        AbstractModule.addAttributes(s, "attackSpeed", -0.2D);
        WeaponRivenModule.setCycle(s, 3);
        KuvaItemData.setName(s, Component.literal("Crita-visican"));
        return s;
    }

    static ItemStack warframeRiven() {
        ItemStack s = new ItemStack(KuvaLichItems.WARFRAME_RIVEN_MODULE.get());
        AbstractModule.setType(s, "riven_warframe_module");
        AbstractModule.addAttributes(s, "health", 0.7D);
        AbstractModule.addAttributes(s, "shield", 0.45D);
        WarframeRivenModule.setCycle(s, 1);
        return s;
    }

    static ItemStack ephemera() {
        ItemStack s = EphemeraItem.create(EphemeraType.COIL, "poison", "Vesk Arru");
        EphemeraItem.applyLook(s, 0x123456, 0x654321, EphemeraItem.GRADIENT_VERTICAL, 1.25F, 0.5F);
        return s;
    }

    /** 六个附魔各一件 */
    static List<ItemStack> enchanted() {
        List<ItemStack> out = new ArrayList<>();
        out.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.EXPERIENCE_COLLECTOR.get(), 3));
        out.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.REQUIEM_DESTROYED.get(), 1));
        out.add(enchant(Items.IRON_SWORD, KuvaLichEnchantments.LETHAL.get(), 3));
        out.add(enchant(Items.IRON_SWORD, KuvaLichEnchantments.FIRST_STRIKE.get(), 2));
        out.add(enchant(Items.IRON_CHESTPLATE, KuvaLichEnchantments.ESCORT.get(), 2));
        out.add(enchant(Items.IRON_BOOTS, KuvaLichEnchantments.DEATH_RESISTANCE.get(), 3));
        return out;
    }

    static ItemStack enchant(Item item, Enchantment e, int level) {
        ItemStack s = new ItemStack(item);
        s.addEnchantment(e, level);
        return s;
    }

    /** 原版那几项都占上：改名（带颜色、去斜体）、描述、耐久、修理费、不毁、隐藏、模型、原版附魔 */
    static ItemStack named() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        KuvaItemData.setName(s, Component.translatable("item.kuvalich.gram_prime").withStyle(st -> st.withColor(0xFF5500).withItalic(false))
                .append(Component.literal(" +3").withStyle(st -> st.withBold(true))));
        NBTTagList lore = new NBTTagList();
        // 1.12.2：描述是纯字符串，没有翻译键和参数这一说
        lore.appendTag(new NBTTagString("第一行"));
        lore.appendTag(new NBTTagString("kuvalich.test.lore 7"));
        s.getOrCreateSubCompound("display").setTag("Lore", lore);
        s.setItemDamage(37);
        s.setRepairCost(5);
        tagOf(s).setBoolean("Unbreakable", true);
        tagOf(s).setInteger("HideFlags", 3);
        tagOf(s).setInteger("CustomModelData", 12);
        s.addEnchantment(Enchantments.SHARPNESS, 4);
        s.addEnchantment(Enchantments.UNBREAKING, 2);
        return s;
    }

    /** 武器里有一张卡的 id 没注册（装着这张卡的模组被卸了），另一张带着没注册的附魔 */
    static ItemStack withUnknownModule() {
        ItemStack s = fullWeapon();
        NBTTagList list = tagOf(s).getCompoundTag(WEAPON_MODULES).getTagList("modules", Constants.NBT.TAG_COMPOUND);
        list.set(7, unknownItem());
        NBTTagCompound partial = list.getCompoundTagAt(6);
        addUnknownEnchant(partial.getCompoundTag("tag"));
        return s;
    }

    static ItemStack withUnknownEnchant(ItemStack s) {
        addUnknownEnchant(tagOf(s));
        return s;
    }

    static NBTTagCompound unknownItem() {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("id", "othermod:thing");
        t.setByte("Count", (byte) 2);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Power", 9);
        tag.setString("Owner", "kl");
        t.setTag("tag", tag);
        return t;
    }

    static void addUnknownEnchant(NBTTagCompound tag) {
        // 1.12.2：附魔写数字 id，4000 没有注册
        NBTTagList list = tag.getTagList("ench", Constants.NBT.TAG_COMPOUND);
        NBTTagCompound e = new NBTTagCompound();
        e.setShort("id", (short) 4000);
        e.setShort("lvl", (short) 2);
        list.appendTag(e);
        tag.setTag("ench", list);
    }

    private static NBTTagCompound tagOf(ItemStack s) {
        if (!s.hasTagCompound()) {
            s.setTagCompound(new NBTTagCompound());
        }
        return s.getTagCompound();
    }

    private static void pinModuleLevels() {
        KuvaTestKit.override(ModConfig.KUVA_LICH.enableModuleLevelSystem, true);
        KuvaTestKit.override(ModConfig.KUVA_LICH.moduleMaxLevel, 10);
    }

    // ==================== 玩家数据 ====================

    /** 和 Forge 的 PlayerDataGoldenTests 填的一样，两端的逻辑值应当一字不差 */
    static void fill(EntityPlayerMP p) {
        RequiemCard c = card(p);
        c.setKuvaLevel(9);
        c.setUnlockedCardStatus(2);
        c.setDecryptionProgress(4);
        c.setOneAnswer(1);
        c.setTwoAnswer(3);
        c.setThreeAnswer(6);
        c.setOneRiddle(2);
        c.setTwoRiddle(4);
        c.setOneCard(new ItemStack(Items.PAPER));
        c.setTwoCard(new ItemStack(Items.MAP));
        c.setMinimumLevelWeapon(20);
        c.setMaximumLevelWeapon(60);
        WarframeModules m = modules(p);
        ItemStack[] mods = new ItemStack[8];
        for (int i = 0; i < mods.length; i++) {
            mods[i] = new ItemStack(Items.PAPER);
            int level = i + 1;
            KuvaItemData.updateSub(mods[i], "kuvalich_modules", t -> t.setInteger("ModuleLevel", level));
        }
        setModules(m, mods);
        ItemStack eph = EphemeraItem.create(EphemeraType.COIL, "poison", "Vesk Arru");
        EphemeraItem.setColors(eph, 0x123456, 0x654321);
        m.setEphemera(eph);
        PlayerLedger.setInbox(p, Compat.listOf(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 70)));
        NBTTagCompound finale = new NBTTagCompound();
        finale.setInteger("generation", 3);
        finale.setBoolean("convert", false);
        PlayerLedger.putFinaleTag(p, finale);
        NBTTagCompound ally = new NBTTagCompound();
        ally.setInteger("generation", 2);
        ally.setString("name", "Hes Mira");
        PlayerLedger.setAllies(p, Compat.listOf(ally));
        PlayerLedger.setActiveAlly(p, 2);
        PlayerLedger.setAllyCooldownUntil(p, 123456L);
        KuvaPlayerData.get().persistedForWrite(p).setBoolean(GUIDE_FLAG, true);
    }

    private static void setModules(WarframeModules m, ItemStack[] mods) {
        m.setOne(mods[0]);
        m.setTwo(mods[1]);
        m.setThree(mods[2]);
        m.setFour(mods[3]);
        m.setFive(mods[4]);
        m.setSix(mods[5]);
        m.setSeven(mods[6]);
        m.setEight(mods[7]);
    }

    private static void onlyRead(EntityPlayerMP p) {
        RequiemGateMenu menu = new RequiemGateMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = menu;
        p.closeContainer();
        PlayerLedger.getFinale(p);
        PlayerLedger.hasFinale(p);
        PlayerLedger.getInbox(p);
        PlayerLedger.inboxCount(p);
        PlayerLedger.getAllies(p);
        PlayerLedger.getActiveAlly(p);
        PlayerLedger.getAllyCooldownUntil(p);
    }

    private static RequiemCard card(EntityPlayer p) {
        return KuvaTestKit.require(KuvaPlayerData.get().card(p), () -> new IllegalStateException("玩家身上没有安魂卡数据"));
    }

    private static WarframeModules modules(EntityPlayer p) {
        return KuvaTestKit.require(KuvaPlayerData.get().modules(p), () -> new IllegalStateException("玩家身上没有战甲数据"));
    }

    /** 一个玩家身上本模组的数据和背包，按逻辑值写 */
    static void exportPlayer(LogicText out, String who, EntityPlayer p) {
        out.line("== " + who + " 安魂卡");
        out.tree("", card(p).serializeNBT());
        out.line("== " + who + " 战甲");
        out.tree("", modules(p).serializeNBT());
        out.line("== " + who + " 死亡保留");
        out.tree("", KuvaPlayerData.get().persistedRead(p));
        out.line("== " + who + " 其余自定义数据");
        // Forge 的 getPersistentData 根上挂着死亡保留那棵，上面已经写过
        NBTTagCompound rest = KuvaPlayerData.get().volatileData(p).copy();
        rest.removeTag("PlayerPersisted");
        out.tree("", rest);
        out.line("== " + who + " 背包");
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            ItemStack s = p.inventory.getStackInSlot(i);
            if (!s.isEmpty()) {
                out.kv("背包 " + i, LogicText.item(s));
            }
        }
        for (int i = 0; i < p.getInventoryEnderChest().getSizeInventory(); i++) {
            ItemStack s = p.getInventoryEnderChest().getStackInSlot(i);
            if (!s.isEmpty()) {
                out.kv("末影箱 " + i, LogicText.item(s));
            }
        }
    }

    @GameTest(template = "empty", batch = PLAYERS, timeoutTicks = 40)
    public static void playerDataLogic(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        EntityPlayerMP full = KuvaTestKit.player(h);
        EntityPlayerMP empty = KuvaTestKit.player(h);
        fill(full);
        onlyRead(empty);

        LogicText logic = new LogicText("PlayerDataLogic").alias(full.getUniqueID(), "玩家满").alias(empty.getUniqueID(), "玩家空");
        exportPlayer(logic, "满", full);
        exportPlayer(logic, "空", empty);
        logic.write(server);

        if (Services.testing().loader() == TestPlatform.Loader.FABRIC) {
            fabricRaw(h, full, empty);
        }
        h.succeed();
    }

    /** Fabric 的玩家数据原始金样：存档里的 {@code KuvaLich} 子树，读回再存、以及基准存档读回再存，子树都不变 */
    private static void fabricRaw(GameTestHelper h, EntityPlayerMP full, EntityPlayerMP empty) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        NBTTagCompound fullTag = full.writeToNBT(new NBTTagCompound());
        NBTTagCompound emptyTag = empty.writeToNBT(new NBTTagCompound());
        GoldenText out = new GoldenText("PlayerDataGolden").alias(full.getUniqueID(), "玩家满").alias(empty.getUniqueID(), "玩家空");
        dumpFabric(out, "满", fullTag);
        dumpFabric(out, "空", emptyTag);
        out.write(server);
        writeSnbt(server, "kuvalich-golden", "PlayerDataGolden_full.snbt", fullTag);
        writeSnbt(server, "kuvalich-golden", "PlayerDataGolden_empty.snbt", emptyTag);

        for (NBTTagCompound saved : new NBTTagCompound[]{fullTag, emptyTag}) {
            NBTTagCompound again = reload(h, full, saved);
            h.assertTrue(same(saved, again, "KuvaLich"),
                    "存档读回再存，KuvaLich 子树应当不变\n前 " + saved.getTag("KuvaLich") + "\n后 " + again.getTag("KuvaLich"));
        }
        Path base = server.getDataDirectory().toPath().resolve("kuvalich-golden-base");
        for (String f : new String[]{"PlayerDataGolden_full.snbt", "PlayerDataGolden_empty.snbt"}) {
            Path old = base.resolve(f);
            if (!Files.exists(old)) {
                continue;
            }
            NBTTagCompound oldTag = readSnbt(h, old);
            NBTTagCompound again = reload(h, full, oldTag);
            h.assertTrue(same(oldTag, again, "KuvaLich"),
                    "基准存档 " + f + " 读回再存丢了东西\n旧 " + oldTag.getTag("KuvaLich") + "\n新 " + again.getTag("KuvaLich"));
            LogUtil.info("LogicGoldenTests 基准存档 " + f + " 读回再存一致");
        }
    }

    private static void dumpFabric(GoldenText out, String who, NBTTagCompound saved) {
        out.line("== " + who + " KuvaLich" + (saved.hasKey("KuvaLich") ? "" : "（没有）"));
        NBTTagCompound root = saved.getCompoundTag("KuvaLich");
        for (String k : root.getKeySet().stream().sorted().collect(Compat.toList())) {
            out.line(k + " = " + root.getTag(k));
        }
    }

    private static NBTTagCompound reload(GameTestHelper h, EntityPlayerMP like, NBTTagCompound saved) {
        EntityPlayerMP back = new EntityPlayerMP(h.getLevel().getMinecraftServer(), h.getLevel(), like.getGameProfile(),
                new PlayerInteractionManager(h.getLevel()));
        back.readFromNBT(saved);
        return back.writeToNBT(new NBTTagCompound());
    }

    private static boolean same(NBTTagCompound a, NBTTagCompound b, String key) {
        NBTBase x = a.getTag(key);
        NBTBase y = b.getTag(key);
        return x == null ? y == null : x.equals(y);
    }

    private static void writeSnbt(MinecraftServer server, String dir, String file, NBTTagCompound tag) {
        try {
            Path d = server.getDataDirectory().toPath().resolve(dir);
            Files.createDirectories(d);
            Compat.writeString(d.resolve(file), tag.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    private static NBTTagCompound readSnbt(GameTestHelper h, Path file) {
        try {
            return JsonToNBT.getTagFromJson(Compat.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | NBTException e) {
            throw new IllegalStateException("读不了 " + file + "：" + e, e);
        }
    }

    // ==================== 全套存档的玩家底子、存档读回 ====================

    /**
     * 「什么都有」的玩家：每种模组物品各一件（背包、末影箱放不下的装进潜影盒）、满 8 张卡的武器、六个附魔、
     * 三格安魂卡、战甲 9 格、没收物品、收件箱、终结账、指南已发标记。存档原文写进 {@code kuvalich-golden/SaveFixture_player.snbt}，
     * 读不出 / 部分可读的条目由造存档的脚本另外插。
     */
    @GameTest(template = "empty", batch = SAVES, timeoutTicks = 40)
    public static void saveFixture(GameTestHelper h) {
        pinModuleLevels();
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        p.getInventoryEnderChest().clear();

        RequiemCard c = card(p);
        c.setKuvaLevel(12);
        c.setUnlockedCardStatus(1);
        c.setDecryptionProgress(2);
        c.setOneAnswer(2);
        c.setTwoAnswer(5);
        c.setThreeAnswer(7);
        c.setOneRiddle(1);
        c.setTwoRiddle(3);
        c.setMinimumLevelWeapon(30);
        c.setMaximumLevelWeapon(70);
        c.setOneCard(new ItemStack(KuvaLichItems.KHRA_CARD.get()));
        c.setTwoCard(new ItemStack(KuvaLichItems.NETRA_CARD.get()));
        c.setThreeCard(new ItemStack(KuvaLichItems.XATA_CARD.get()));
        c.setLichName("Hes Mira");
        c.addConfiscatedItem(weapon(KuvaLichItems.MACHETE.get(), 40));
        c.addConfiscatedItem(new ItemStack(KuvaLichItems.KUVA.get(), 12));

        WarframeModules m = modules(p);
        ItemStack[] mods = {
                module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "vitality", "health", 0.4D, 5),
                module(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), "steel_fiber", "armor", 0.6D, 2),
                module(KuvaLichItems.WARFRAME_RARE_MODULE.get(), "redirection", "shield", 1.0D, 1),
                module(KuvaLichItems.WARFRAME_PRIME_MODULE.get(), "primed_flow", "shieldRecoveryRate", 1.85D, 9),
                module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "flow", "sprintSpeed", 0.3D, 4),
                module(KuvaLichItems.WARFRAME_UNCOMMON_MODULE.get(), "streamline", "fallProtection", 0.5D, 3),
                module(KuvaLichItems.WARFRAME_RARE_MODULE.get(), "intensify", "diggingSpeed", 0.3D, 6),
                warframeRiven()
        };
        setModules(m, mods);
        m.setEphemera(ephemera());

        PlayerLedger.setInbox(p, Compat.listOf(new ItemStack(Items.DIAMOND, 3), weapon(KuvaLichItems.PENNANT.get(), 55)));
        Finale finale = new Finale(4, 778899L, "Hes Mira", 3, 2, 45, "melee", "coil",
                Compat.listOf(new ItemStack(KuvaLichItems.KUVA.get(), 120), new ItemStack(KuvaLichItems.RIVEN_SLIVER.get())),
                Compat.listOf(weapon(KuvaLichItems.VITRICA.get(), 35)), "minecraft:overworld", 10.5D, 64.0D, -3.5D);
        PlayerLedger.setFinale(p, finale);
        KuvaPlayerData.get().persistedForWrite(p).setBoolean(GUIDE_FLAG, true);

        List<ItemStack> loose = new ArrayList<>();
        loose.add(fullWeapon());
        loose.addAll(enchanted());
        loose.add(ephemera());
        loose.add(weaponRiven());
        loose.add(named());
        Item.REGISTRY.getKeys().stream().filter(id -> id.getResourceDomain().equals(Reference.MOD_ID)).sorted()
                .forEach(id -> loose.add(new ItemStack(Item.REGISTRY.getObject(id))));
        p.setItemStackToSlot(EntityEquipmentSlot.CHEST, enchant(Items.IRON_CHESTPLATE, KuvaLichEnchantments.ESCORT.get(), 2));
        p.setItemStackToSlot(EntityEquipmentSlot.FEET, enchant(Items.IRON_BOOTS, KuvaLichEnchantments.DEATH_RESISTANCE.get(), 3));
        p.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(KuvaLichItems.KUVA.get(), 5));
        int next = 0;
        int idx = 0;
        // 主背包 0~35，末影箱 27 格，剩下的进潜影盒
        while (idx < loose.size() && next < 36) {
            p.inventory.setInventorySlotContents(next++, loose.get(idx++));
        }
        int ender = 0;
        while (idx < loose.size() && ender < 26) {
            p.getInventoryEnderChest().setInventorySlotContents(ender++, loose.get(idx++));
        }
        if (idx < loose.size()) {
            NBTTagList items = new NBTTagList();
            for (int slot = 0; idx < loose.size() && slot < 27; slot++) {
                NBTTagCompound t = KuvaStackIO.save(loose.get(idx++));
                t.setByte("Slot", (byte) slot);
                items.appendTag(t);
            }
            ItemStack box = new ItemStack(Blocks.PURPLE_SHULKER_BOX);
            NBTTagCompound bet = new NBTTagCompound();
            bet.setTag("Items", items);
            tagOf(box).setTag("BlockEntityTag", bet);
            p.getInventoryEnderChest().setInventorySlotContents(ender, box);
        }
        h.assertTrue(idx == loose.size(), "全套存档放不下：还剩 " + (loose.size() - idx) + " 件");

        NBTTagCompound saved = p.writeToNBT(new NBTTagCompound());
        writeSnbt(h.getLevel().getMinecraftServer(), "kuvalich-golden", "SaveFixture_player.snbt", saved.copy());
        try {
            Path d = h.getLevel().getMinecraftServer().getDataDirectory().toPath().resolve("kuvalich-golden");
            try (OutputStream o = Files.newOutputStream(d.resolve("SaveFixture_player.dat"))) {
                CompressedStreamTools.writeCompressed(saved, o);
            }
        } catch (IOException e) {
            throw new IllegalStateException("写不了 SaveFixture_player.dat", e);
        }
        LogicText out = new LogicText("SaveFixture_player").alias(p.getUniqueID(), "玩家");
        exportPlayer(out, "玩家", p);
        out.write(h.getLevel().getMinecraftServer());
        h.succeed();
    }

    /**
     * 服务端目录下 {@code kuvalich-saves-in/} 里的玩家存档（{@code <名字>.snbt} 或 {@code .dat}）逐个读进新玩家对象，
     * 按逻辑值导出到 {@code kuvalich-logic/save_<名字>.txt}；再存一遍、读进另一个对象再导出，两次要相同。
     * 目录不在就什么都不做。
     */
    @GameTest(template = "empty", batch = SAVES, timeoutTicks = 40)
    public static void saveReadback(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        Path in = server.getDataDirectory().toPath().resolve("kuvalich-saves-in");
        if (!Files.isDirectory(in)) {
            h.succeed();
            return;
        }
        List<Path> files;
        try (Stream<Path> s = Files.list(in)) {
            files = s.filter(f -> f.toString().endsWith(".snbt") || f.toString().endsWith(".dat")).sorted().collect(Compat.toList());
        } catch (IOException e) {
            throw new IllegalStateException("列不了 " + in, e);
        }
        List<String> bad = new ArrayList<>();
        for (Path f : files) {
            String name = f.getFileName().toString().replaceAll("\\.(snbt|dat)$", "");
            NBTTagCompound tag;
            try {
                tag = f.toString().endsWith(".dat") ? readDat(f) : readSnbt(h, f);
            } catch (IOException e) {
                throw new IllegalStateException("读不了 " + f, e);
            }
            EntityPlayerMP first = loaded(h, tag);
            LogicText a = new LogicText("save_" + name).alias(first.getUniqueID(), "玩家");
            exportPlayer(a, "玩家", first);
            a.write(server);
            EntityPlayerMP second = loaded(h, first.writeToNBT(new NBTTagCompound()));
            LogicText b = new LogicText("save_" + name).alias(second.getUniqueID(), "玩家");
            exportPlayer(b, "玩家", second);
            if (!a.text().equals(b.text())) {
                bad.add(name);
                writeText(server, "save_" + name + ".again.txt", b.text());
            }
        }
        h.assertTrue(bad.isEmpty(), "这些存档读进来存一遍再读，逻辑值变了：" + bad);
        h.succeed();
    }

    private static NBTTagCompound readDat(Path f) throws IOException {
        try (InputStream in = Files.newInputStream(f)) {
            return CompressedStreamTools.readCompressed(in);
        }
    }

    private static EntityPlayerMP loaded(GameTestHelper h, NBTTagCompound tag) {
        // 档里的 UUID 原样用，别名才对得上
        java.util.UUID id = tag.hasUniqueId("UUID") ? tag.getUniqueId("UUID") : java.util.UUID.randomUUID();
        EntityPlayerMP p = new EntityPlayerMP(h.getLevel().getMinecraftServer(), h.getLevel(),
                new com.mojang.authlib.GameProfile(id, "kl_save"), new PlayerInteractionManager(h.getLevel()));
        p.readFromNBT(tag);
        return p;
    }

    private static void writeText(MinecraftServer server, String file, String text) {
        try {
            Files.createDirectories(LogicText.dir(server));
            Compat.writeString(LogicText.dir(server).resolve(file), text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    // ==================== 伤害结算表 ====================

    private static final float HP = 1000.0F;

    /** 不暴击、不触发元素、伤害 ×3 的开光铁剑 */
    private static ItemStack panel(double crit, double critMult) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 3.0D);
        base.setDouble("criticalStrikeProbability", crit);
        base.setDouble("criticalStrikeMultiplier", critMult);
        base.setDouble("triggerChance", 0.0D);
        KuvaItemData.update(sword, t -> t.setTag(WEAPON_MODULES, base));
        return sword;
    }

    private static ItemStack panelWithCard() {
        ItemStack s = panel(0.0D, 1.0D);
        NBTTagList list = new NBTTagList();
        list.appendTag(KuvaStackIO.save(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage", 1.2D, 0)));
        for (int i = 1; i < 8; i++) {
            list.appendTag(KuvaStackIO.save(ItemStack.EMPTY));
        }
        KuvaItemData.updateSub(s, WEAPON_MODULES, b -> b.setTag("modules", list));
        return s;
    }

    private static ItemStack kuvaWeapon() {
        ItemStack s = weapon(KuvaLichItems.GRAM_PRIME.get(), 60);
        KuvaItemData.updateSub(s, WEAPON_MODULES, base -> {
            base.setDouble("criticalStrikeProbability", 0.0D);
            base.setDouble("triggerChance", 0.0D);
        });
        return s;
    }

    private @Desugar record Weapon(String name, Supplier<ItemStack> stack, boolean halfHp) {
    }

    private @Desugar record Target(String name, Consumer<EntityLivingBase> setup, boolean zombie) {
    }

    private static <T extends EntityLiving> T dummy(GameTestHelper h, Class<T> type, Vec3d at) {
        T mob = h.spawn(type, at);
        mob.setNoAI(true);
        mob.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HP);
        mob.setHealth(HP);
        return mob;
    }

    private static String hit(EntityLivingBase target, DamageSource src, float amount) {
        float hp = target.getHealth();
        float abs = target.getAbsorptionAmount();
        boolean in = target.attackEntityFrom(src, amount);
        return "伤害 " + amount + " | 打进 " + in + " | 扣血 " + (hp - target.getHealth())
                + " | 扣吸收 " + (abs - target.getAbsorptionAmount());
    }

    @GameTest(template = "empty", batch = DAMAGE, timeoutTicks = 200)
    public static void damageTable(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityPlayerMP shielded = KuvaTestKit.player(h);
        EntityPlayerMP resist = KuvaTestKit.player(h);
        // 新进服的玩家前 60 tick 不吃伤害
        h.runAfterDelay(65, () -> {
            LogicText out = new LogicText("DamageTable");
            Vec3d at = new Vec3d(1.5D, 1.0D, 1.5D);
            List<Weapon> weapons = Compat.listOf(
                    new Weapon("空手", () -> ItemStack.EMPTY, false),
                    new Weapon("铁剑", () -> new ItemStack(Items.IRON_SWORD), false),
                    new Weapon("面板×3", () -> panel(0.0D, 1.0D), false),
                    new Weapon("面板+先攻I", () -> {
                        ItemStack s = panel(0.0D, 1.0D);
                        s.addEnchantment(KuvaLichEnchantments.FIRST_STRIKE.get(), 1);
                        return s;
                    }, false),
                    new Weapon("面板+致命III 目标半血", () -> {
                        ItemStack s = panel(0.0D, 1.0D);
                        s.addEnchantment(KuvaLichEnchantments.LETHAL.get(), 3);
                        return s;
                    }, true),
                    new Weapon("面板必暴击×2", () -> panel(1.0D, 2.0D), false),
                    new Weapon("面板+近战伤害卡", LogicGoldenTests::panelWithCard, false),
                    new Weapon("格拉姆Prime 60级", LogicGoldenTests::kuvaWeapon, false));
            List<Target> targets = Compat.listOf(
                    new Target("猪", e -> {
                    }, false),
                    new Target("僵尸", e -> {
                    }, true),
                    new Target("僵尸+铁胸甲", e -> e.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)), true),
                    new Target("僵尸+吸收4", e -> e.setAbsorptionAmount(4.0F), true));
            for (Weapon w : weapons) {
                for (Target t : targets) {
                    p.setHeldItem(EnumHand.MAIN_HAND, w.stack().get());
                    EntityLivingBase e = t.zombie() ? dummy(h, EntityZombie.class, at) : dummy(h, EntityPig.class, at);
                    t.setup().accept(e);
                    if (w.halfHp()) {
                        e.setHealth(HP / 2.0F);
                    }
                    out.line(w.name() + " → " + t.name() + " | " + hit(e, DamageSource.causePlayerDamage(p), 10.0F));
                    e.setDead();
                }
            }

            // 无敌帧：同一 tick 连打三下，第二下比第一下小、第三下比第一下大
            for (Weapon w : Compat.listOf(weapons.get(0), weapons.get(2))) {
                p.setHeldItem(EnumHand.MAIN_HAND, w.stack().get());
                EntityLivingBase e = dummy(h, EntityPig.class, at);
                float[] seq = {10.0F, 5.0F, 15.0F};
                for (int i = 0; i < seq.length; i++) {
                    out.line(w.name() + " → 猪 无敌帧第 " + (i + 1) + " 下 | " + hit(e, DamageSource.causePlayerDamage(p), seq[i]));
                }
                e.setDead();
            }

            // 不是玩家打的
            p.setHeldItem(EnumHand.MAIN_HAND, panel(0.0D, 1.0D));
            EntityLiving zombie = dummy(h, EntityZombie.class, new Vec3d(3.5D, 1.0D, 3.5D));
            zombie.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, panel(0.0D, 1.0D));
            for (Target t : Compat.listOf(targets.get(0), targets.get(2))) {
                EntityLivingBase e = t.zombie() ? dummy(h, EntityZombie.class, at) : dummy(h, EntityPig.class, at);
                t.setup().accept(e);
                out.line("僵尸拿面板剑 → " + t.name() + " | " + hit(e, DamageSource.causeMobDamage(zombie), 10.0F));
                e.setDead();
            }
            zombie.setDead();
            EntityLivingBase g = dummy(h, EntityPig.class, at);
            out.line("通用伤害 → 猪 | " + hit(g, DamageSource.GENERIC, 10.0F));
            g.setDead();
            EntityLivingBase shot = dummy(h, EntityPig.class, at);
            EntityTippedArrow arrow = new EntityTippedArrow(h.getLevel(), p);
            out.line("玩家的箭（手持面板剑）→ 猪 | " + hit(shot, DamageSource.causeArrowDamage(arrow, p), 10.0F));
            shot.setDead();
            arrow.setDead();

            // 目标身上的附魔
            for (boolean fullHp : new boolean[]{true, false}) {
                p.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
                EntityLivingBase e = dummy(h, EntityZombie.class, at);
                e.setItemStackToSlot(EntityEquipmentSlot.CHEST, enchant(Items.IRON_CHESTPLATE, KuvaLichEnchantments.ESCORT.get(), 3));
                if (!fullHp) {
                    e.setHealth(HP - 1.0F);
                }
                out.line("空手 → 僵尸+护送III胸甲 " + (fullHp ? "满血" : "差 1 血") + " | " + hit(e, DamageSource.causePlayerDamage(p), 10.0F));
                e.setDead();
            }

            // 玩家挨打：战甲护盾（吸收）、摔落减免、死亡抵抗
            ItemStack shield = module(KuvaLichItems.WARFRAME_RARE_MODULE.get(), "redirection", "shield", 1.0D, 0);
            ItemStack fall = module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "streamline", "fallProtection", 0.5D, 0);
            modules(shielded).setOne(shield);
            modules(shielded).setTwo(fall);
            shielded.setAbsorptionAmount(6.0F);
            shielded.setHealth(20.0F);
            // 生物打玩家按难度缩放，两端测试服的难度不一样，这里用通用伤害
            out.line("通用 4 → 玩家（护盾卡、吸收6）| " + hit(shielded, DamageSource.GENERIC, 4.0F));
            shielded.hurtResistantTime = 0;
            shielded.setAbsorptionAmount(0.0F);
            out.line("摔落 → 玩家（摔落减免卡）| " + hit(shielded, DamageSource.FALL, 8.0F));
            resist.setItemStackToSlot(EntityEquipmentSlot.FEET, enchant(Items.IRON_BOOTS, KuvaLichEnchantments.DEATH_RESISTANCE.get(), 3));
            resist.addExperience(5000);
            resist.setHealth(10.0F);
            int xp0 = resist.experienceTotal;
            out.line("通用 15 → 玩家（死亡抵抗III、10 血）| " + hit(resist, DamageSource.GENERIC, 15.0F)
                    + " | 扣经验 " + (xp0 - resist.experienceTotal));

            // 真的挥一下（Player.attack，满蓄力）
            for (Weapon w : Compat.listOf(weapons.get(0), weapons.get(2), weapons.get(7))) {
                p.setHeldItem(EnumHand.MAIN_HAND, w.stack().get());
                EntityLivingBase e = dummy(h, EntityPig.class, new Vec3d(1.5D, 1.0D, 2.5D));
                fullCharge(p);
                float hp = e.getHealth();
                p.attackTargetEntityWithCurrentItem(e);
                out.line("挥击 " + w.name() + " → 猪 | 扣血 " + (hp - e.getHealth()));
                e.setDead();
            }
            h.getLevel().getEntitiesWithinAABB(EntityLiving.class, new AxisAlignedBB(h.absolutePos(BlockPos.ORIGIN)).grow(16.0D)).forEach(Entity::setDead);
            out.write(h.getLevel().getMinecraftServer());
            h.succeed();
        });
    }

    private static void fullCharge(EntityPlayer p) {
        MockPlayers.setSwingTicks(p, 1000);
    }

    // ==================== 补充基准：水生生物、护甲公式、武器格取出 ====================

    private static final String EXTRA = "kl_logic_extra";

    /** 只带一张灾厄克星卡的面板，拿来打猪（对照）、鱿鱼、守卫者 */
    private static ItemStack panelWithBane() {
        ItemStack s = panel(0.0D, 1.0D);
        NBTTagList list = new NBTTagList();
        list.appendTag(KuvaStackIO.save(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "illager_hunt", "bane_of_illager", 0.5D, 0)));
        for (int i = 1; i < 8; i++) {
            list.appendTag(KuvaStackIO.save(ItemStack.EMPTY));
        }
        KuvaItemData.updateSub(s, WEAPON_MODULES, b -> b.setTag("modules", list));
        return s;
    }

    /**
     * 水生生物吃哪一条克星词条（1.20.1 的生物类型是 WATER，落在最后一个分支，按灾厄算），
     * 以及护甲、韧性、保护附魔、抗性效果叠在一起时的减伤
     */
    @GameTest(template = "empty", batch = EXTRA, timeoutTicks = 200)
    public static void extraDamageRows(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        // 新进服的玩家前 60 tick 不吃伤害
        h.runAfterDelay(65, () -> {
            LogicText out = new LogicText("ExtraDamage");
            Vec3d at = new Vec3d(1.5D, 1.0D, 1.5D);
            p.setHeldItem(EnumHand.MAIN_HAND, panelWithBane());
            EntityLivingBase pig = dummy(h, EntityPig.class, at);
            out.line("面板+灾厄克星卡 → 猪（对照）| " + hit(pig, DamageSource.causePlayerDamage(p), 10.0F));
            pig.setDead();
            EntityLivingBase squid = dummy(h, EntitySquid.class, at);
            out.line("面板+灾厄克星卡 → 鱿鱼 | " + hit(squid, DamageSource.causePlayerDamage(p), 10.0F));
            squid.setDead();
            EntityLivingBase guardian = dummy(h, EntityGuardian.class, at);
            out.line("面板+灾厄克星卡 → 守卫者 | " + hit(guardian, DamageSource.causePlayerDamage(p), 10.0F));
            guardian.setDead();

            // 护甲值直接钉在属性上：穿上的护甲要等下一 tick 才折成属性，这里是当 tick 就打。
            // 通用伤害无视护甲，改用空手的僵尸去打
            EntityLiving attacker = dummy(h, EntityZombie.class, new Vec3d(3.5D, 1.0D, 3.5D));
            EntityLivingBase armored = dummy(h, EntityZombie.class, at);
            armored.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(20.0D);
            armored.getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS).setBaseValue(8.0D);
            armored.setItemStackToSlot(EntityEquipmentSlot.HEAD, enchant(Items.DIAMOND_HELMET, Enchantments.PROTECTION, 4));
            armored.setItemStackToSlot(EntityEquipmentSlot.CHEST, enchant(Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 4));
            armored.setItemStackToSlot(EntityEquipmentSlot.LEGS, enchant(Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 4));
            armored.setItemStackToSlot(EntityEquipmentSlot.FEET, enchant(Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 4));
            armored.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 1000, 1));
            out.line("僵尸 20 → 僵尸（护甲 20、韧性 8、保护 IV 四件、抗性 II）| " + hit(armored, DamageSource.causeMobDamage(attacker), 20.0F));
            armored.setDead();
            attacker.setDead();

            h.getLevel().getEntitiesWithinAABB(EntityLiving.class, new AxisAlignedBB(h.absolutePos(BlockPos.ORIGIN)).grow(16.0D)).forEach(Entity::setDead);
            out.write(h.getLevel().getMinecraftServer());
            h.succeed();
        });
    }

    /**
     * 武器放在军械库的武器格里、模组格满着，分别用左键拿、右键拿、Q、Ctrl+Q 取出：
     * 每步前后和关界面之后，写菜单九格、光标、背包和地上的东西，看模组格清没清、卡有没有变多或丢
     */
    @GameTest(template = "empty", batch = EXTRA, timeoutTicks = 100)
    public static void extraWeaponTake(GameTestHelper h) {
        pinModuleLevels();
        EntityPlayerMP p = KuvaTestKit.player(h);
        LogicText out = new LogicText("ExtraWeaponTake").alias(p.getUniqueID(), "玩家");
        AxisAlignedBB area = new AxisAlignedBB(new BlockPos(p)).grow(8.0D);
        String[] names = {"左键拿（PICKUP 键 0）", "右键拿（PICKUP 键 1）", "Q（THROW 键 0）", "Ctrl+Q（THROW 键 1）"};
        ClickType[] types = {ClickType.PICKUP, ClickType.PICKUP, ClickType.THROW, ClickType.THROW};
        int[] buttons = {0, 1, 0, 1};
        for (int i = 0; i < names.length; i++) {
            p.inventory.clear();
            h.getLevel().getEntitiesWithinAABB(EntityItem.class, area).forEach(Entity::setDead);
            RequiemWeaponTableMenu menu = new RequiemWeaponTableMenu(20 + i, p.inventory, p.world, new BlockPos(p));
            p.openContainer = menu;
            menu.getSlot(8).putStack(fullWeapon());
            out.line("== " + names[i]);
            dumpWeaponTable(out, "放好武器", menu, p, h.getLevel(), area);
            menu.slotClick(8, buttons[i], types[i], p);
            dumpWeaponTable(out, "点击后", menu, p, h.getLevel(), area);
            menu.onContainerClosed(p);
            p.openContainer = p.inventoryContainer;
            dumpWeaponTable(out, "关界面后", menu, p, h.getLevel(), area);
        }
        h.getLevel().getEntitiesWithinAABB(EntityItem.class, area).forEach(Entity::setDead);
        p.inventory.clear();
        out.write(h.getLevel().getMinecraftServer());
        h.succeed();
    }

    private static void dumpWeaponTable(LogicText out, String when, Container menu, EntityPlayerMP p,
                                        WorldServer level, AxisAlignedBB area) {
        out.line("-- " + when);
        for (int i = 0; i < 9; i++) {
            out.kv("格 " + i, LogicText.item(menu.getSlot(i).getStack()));
        }
        out.kv("光标", LogicText.item(p.inventory.getItemStack()));
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            ItemStack s = p.inventory.getStackInSlot(i);
            if (!s.isEmpty()) {
                out.kv("背包 " + i, LogicText.item(s));
            }
        }
        List<String> drops = new ArrayList<>();
        // 1.12.2：上一步 setDead 清掉的掉落物同一 tick 里还查得到
        for (EntityItem e : level.getEntitiesWithinAABB(EntityItem.class, area, e -> !e.isDead)) {
            drops.add(LogicText.item(e.getItem()));
        }
        drops.sort(null);
        for (String d : drops) {
            out.kv("地上", d);
        }
    }

    @AfterBatch(batch = EXTRA)
    public static void afterExtra(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 实体与经验 ====================

    @GameTest(template = "empty", batch = ENTITIES, timeoutTicks = 100)
    public static void entityAndExperience(GameTestHelper h) {
        LogicText out = new LogicText("EntityExperience");
        WorldServer level = h.getLevel();
        List<Class<? extends EntityLivingBase>> types = Compat.listOf(living(KuvaLichEntities.KUVA_SLAVE.get()),
                living(KuvaLichEntities.KUVA_MASTER.get()), living(KuvaLichEntities.KUVA_LARVLING.get()), EntityZombie.class, EntityPig.class);
        for (Class<? extends EntityLivingBase> type : types) {
            EntityLivingBase e = (EntityLivingBase) EntityRegistry.getEntry(type).newInstance(level);
            h.assertTrue(e != null, "造不出 " + type);
            float half = e.getMaxHealth() / 2.0F;
            e.setHealth(half);
            MobEffects.INSTANT_HEALTH.affectEntity(null, null, e, 0, 1.0D);
            float healed = e.getHealth() - half;
            out.line(EntityRegistry.getEntry(type).getRegistryName() + " | 亡灵 " + (MobType.of(e) == MobType.UNDEAD)
                    + " | 水下呼吸 " + e.canBreatheUnderwater()
                    + " | 瞬间治疗 " + (healed > 0 ? "加血" : healed < 0 ? "扣血" : "不变"));
            e.setDead();
        }

        // 挖矿经验：矿石本身的经验是随机的，这里在最前面钉成 60（本来就是 0 的不动），看两个附魔怎么改
        EntityPlayerMP p = KuvaTestKit.player(h);
        KuvaTestKit.openArena(h, 0, 4, 0, 4);
        BlockPos rel = new BlockPos(2, 0, 2);
        BlockPos abs = h.absolutePos(rel);
        int[] last = {-1};
        // 钉在 HIGH 档最前面：开发环境的 Curios 在 Forge 的 HIGHEST 档按时运把经验重抽一遍，钉在 HIGHEST 会被它盖掉
        KuvaEventBus.Handle pin = KuvaBus.get().on(BlockEvent.BreakEvent.class, EventPriority.HIGH, false, -1000, e -> {
            if (e.getPos().equals(abs) && e.getExpToDrop() > 0) {
                e.setExpToDrop(60);
            }
        });
        // 事件里最后的数：排在灭骸附魔（LOWEST、order 1）之后
        KuvaEventBus.Handle probe = KuvaBus.get().on(BlockEvent.BreakEvent.class, EventPriority.LOWEST, true, 1000, e -> {
            if (e.getPos().equals(abs)) {
                last[0] = e.getExpToDrop();
            }
        });
        try {
            out.kv("expMultiplier", ModConfig.KUVA_LICH.expMultiplier.get());
            List<ItemStack> tools = new ArrayList<>();
            tools.add(new ItemStack(Items.DIAMOND_PICKAXE));
            tools.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.REQUIEM_DESTROYED.get(), 1));
            tools.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.EXPERIENCE_COLLECTOR.get(), 1));
            tools.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.EXPERIENCE_COLLECTOR.get(), 3));
            ItemStack both = enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.REQUIEM_DESTROYED.get(), 1);
            both.addEnchantment(KuvaLichEnchantments.EXPERIENCE_COLLECTOR.get(), 2);
            tools.add(both);
            ItemStack silk = enchant(Items.DIAMOND_PICKAXE, Enchantments.SILK_TOUCH, 1);
            silk.addEnchantment(KuvaLichEnchantments.EXPERIENCE_COLLECTOR.get(), 2);
            tools.add(silk);
            for (ItemStack tool : tools) {
                h.setBlock(rel, KuvaLichBlocks.REQUIEM_ORE.get());
                p.setHeldItem(EnumHand.MAIN_HAND, tool);
                p.interactionManager.tryHarvestBlock(abs);
                AxisAlignedBB box = new AxisAlignedBB(abs).grow(3.0D);
                // 1.12.2：经验球不合并，每个球的值就是它自己的；上一把 setDead 的球同一 tick 里还查得到，要跳过
                int xp = h.getLevel().getEntitiesWithinAABB(EntityXPOrb.class, box).stream().filter(o -> !o.isDead)
                        .mapToInt(EntityXPOrb::getXpValue).sum();
                out.line("安魂矿 " + LogicText.item(tool) + " | 方块还在 " + !h.getLevel().isAirBlock(abs)
                        + " | 事件里 " + last[0] + " | 掉出经验 " + xp);
                last[0] = -1;
                h.getLevel().getEntitiesWithinAABB(EntityXPOrb.class, box).forEach(Entity::setDead);
                h.getLevel().getEntitiesWithinAABB(EntityItem.class, box).forEach(Entity::setDead);
                h.setBlock(rel, Blocks.AIR);
            }
        } finally {
            pin.run();
            probe.run();
        }

        // 生物 tick：一只僵尸跟着世界 tick 一次，自带总线的监听收到几次；取消以后 tickCount 涨不涨。
        // tickCount 是世界在调 tick() 之前加的，手动调 tick() 看不出来，所以按测试的 tick 往后数
        // 1.12.2：对应的字段是 ticksExisted，在实体自己的更新里加
        EntityLiving zombie = h.spawn(EntityZombie.class, new Vec3d(1.5D, 1.0D, 1.5D));
        zombie.setNoAI(true);
        int[] seen = {0};
        int[] before = {0};
        KuvaEventBus.Handle count = KuvaBus.on(EntityTickEvent.Pre.class, EventPriority.HIGHEST, true, e -> {
            if (e.getEntity() == zombie) {
                seen[0]++;
            }
        });
        KuvaEventBus.Handle[] cancel = new KuvaEventBus.Handle[1];
        h.runAfterDelay(2, () -> {
            seen[0] = 0;
            before[0] = zombie.ticksExisted;
        });
        h.runAfterDelay(3, () -> {
            out.line("僵尸跟着世界 tick 一次 | 监听收到 " + seen[0] + " 次 | tickCount +" + (zombie.ticksExisted - before[0]));
            cancel[0] = KuvaBus.on(EntityTickEvent.Pre.class, EventPriority.HIGHEST, false, e -> {
                if (e.getEntity() == zombie) {
                    e.setCanceled(true);
                }
            });
            seen[0] = 0;
            before[0] = zombie.ticksExisted;
        });
        h.runAfterDelay(4, () -> {
            cancel[0].run();
            count.run();
            out.line("僵尸跟着世界 tick 一次（取消）| 监听收到 " + seen[0] + " 次 | tickCount +" + (zombie.ticksExisted - before[0]));
            zombie.setDead();
            out.write(h.getLevel().getMinecraftServer());
            h.succeed();
        });
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends EntityLivingBase> living(EntityEntry entry) {
        return (Class<? extends EntityLivingBase>) entry.getEntityClass();
    }

    @AfterBatch(batch = ITEMS)
    public static void afterItems(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = PLAYERS)
    public static void afterPlayers(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = DAMAGE)
    public static void afterDamage(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = ENTITIES)
    public static void afterEntities(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = SAVES)
    public static void afterSaves(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
