package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.KuvaEventBus;
import pers.roinflam.kuvalich.bus.event.BlockExperienceEvent;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.data.PlayerDataIO;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichBlocks;
import pers.roinflam.kuvalich.init.KuvaLichEnchantments;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.item.module.warframe.WarframeRivenModule;
import pers.roinflam.kuvalich.item.module.weapon.WeaponRivenModule;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.module.warframe.AbsorptionShield;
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

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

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
    private static final String BUS = "kl_logic_bus";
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
        List<ResourceLocation> ids = BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals(Reference.MOD_ID)).sorted().toList();
        logic.line("== 默认（" + ids.size() + " 种）");
        raw.line("== 默认（" + ids.size() + " 种）");
        for (ResourceLocation id : ids) {
            ItemStack s = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
            logic.line(LogicText.item(s));
            raw.line(GoldenText.stack(s));
        }
        logic.line("== 带数据");
        raw.line("== 带数据");
        for (ItemStack s : samples()) {
            logic.line(LogicText.item(s));
            raw.line(GoldenText.stack(s));
        }
        logic.write(h.getLevel().getServer());
        raw.write(h.getLevel().getServer());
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
        out.add(net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
                new net.minecraft.world.item.enchantment.EnchantmentInstance(KuvaTestKit.enchantment(KuvaLichEnchantments.LETHAL), 2)));
        out.add(withUnknownModule());
        out.add(withUnknownEnchant(new ItemStack(Items.IRON_SWORD)));
        return out;
    }

    static ItemStack weapon(Item item, int level) {
        ItemStack s = new ItemStack(item);
        CompoundTag own = new CompoundTag();
        own.putInt("Number", level);
        KuvaItemData.update(s, t -> t.put(Reference.MOD_ID, own));
        CompoundTag base = new CompoundTag();
        base.putDouble("damage", 1.1D);
        base.putDouble("criticalStrikeProbability", 0.3D);
        base.putDouble("criticalStrikeMultiplier", 2.5D);
        base.putDouble("triggerChance", 0.25D);
        KuvaItemData.update(s, t -> t.put(WEAPON_MODULES, base));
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
        ListTag list = new ListTag();
        for (int i = 0; i < cards.length; i++) {
            ItemStack m = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), cards[i][0], cards[i][1], 0.1D * (i + 1), i);
            list.add(KuvaStackIO.save(m, KuvaTestKit.registries()));
        }
        KuvaItemData.updateSub(s, WEAPON_MODULES, b -> b.put("modules", list));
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
        out.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.EXPERIENCE_COLLECTOR, 3));
        out.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.REQUIEM_DESTROYED, 1));
        out.add(enchant(Items.IRON_SWORD, KuvaLichEnchantments.LETHAL, 3));
        out.add(enchant(Items.IRON_SWORD, KuvaLichEnchantments.FIRST_STRIKE, 2));
        out.add(enchant(Items.IRON_CHESTPLATE, KuvaLichEnchantments.ESCORT, 2));
        out.add(enchant(Items.IRON_BOOTS, KuvaLichEnchantments.DEATH_RESISTANCE, 3));
        return out;
    }

    static ItemStack enchant(Item item, ResourceKey<Enchantment> e, int level) {
        return KuvaTestKit.enchant(new ItemStack(item), e, level);
    }

    /** 原版那几项都占上：改名（带颜色、去斜体）、描述、耐久、修理费、不毁、隐藏、模型、原版附魔 */
    static ItemStack named() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        KuvaItemData.setName(s, Component.translatable("item.kuvalich.gram_prime").withStyle(st -> st.withColor(0xFF5500).withItalic(false))
                .append(Component.literal(" +3").withStyle(st -> st.withBold(true))));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("第一行"), Component.translatable("kuvalich.test.lore", 7))));
        s.setDamageValue(37);
        s.set(DataComponents.REPAIR_COST, 5);
        s.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(12));
        KuvaTestKit.enchant(s, Enchantments.SHARPNESS, 4);
        KuvaTestKit.enchant(s, Enchantments.UNBREAKING, 2);
        // HideFlags 3：附魔和属性修饰符不进提示框，1.21.1 拆成这两个组件各自的开关
        s.set(DataComponents.ENCHANTMENTS, s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).withTooltip(false));
        s.set(DataComponents.ATTRIBUTE_MODIFIERS,
                s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).withTooltip(false));
        return s;
    }

    /** 武器里有一张卡的 id 没注册（装着这张卡的模组被卸了），另一张带着没注册的附魔 */
    static ItemStack withUnknownModule() {
        ItemStack s = fullWeapon();
        ListTag list = KuvaItemData.getListCopy(s, WEAPON_MODULES, "modules", Tag.TAG_COMPOUND);
        list.set(7, unknownItem());
        CompoundTag partial = list.getCompound(6);
        CompoundTag components = partial.getCompound("components");
        partial.put("components", components);
        addUnknownEnchant(components);
        KuvaItemData.updateSub(s, WEAPON_MODULES, b -> b.put("modules", list));
        return s;
    }

    /**
     * 1.21.1 的物品上放不下没注册的附魔，这里照原版读背包那样读一遍带着它的存档写法（读的时候没注册的附魔被剥掉）
     */
    static ItemStack withUnknownEnchant(ItemStack s) {
        CompoundTag saved = KuvaStackIO.save(s, KuvaTestKit.registries());
        CompoundTag components = saved.getCompound("components");
        saved.put("components", components);
        addUnknownEnchant(components);
        return ItemStack.parseOptional(KuvaTestKit.registries(), saved);
    }

    static CompoundTag unknownItem() {
        CompoundTag t = new CompoundTag();
        t.putString("id", "othermod:thing");
        t.putByte("Count", (byte) 2);
        CompoundTag tag = new CompoundTag();
        tag.putInt("Power", 9);
        tag.putString("Owner", "kl");
        t.put("tag", tag);
        return t;
    }

    /** 往物品的组件里加一条 {@code othermod:ench} 2 级（1.21.1 的写法：{@code minecraft:enchantments.levels}） */
    static void addUnknownEnchant(CompoundTag components) {
        CompoundTag ench = components.getCompound("minecraft:enchantments");
        CompoundTag levels = ench.getCompound("levels");
        levels.putInt("othermod:ench", 2);
        ench.put("levels", levels);
        components.put("minecraft:enchantments", ench);
    }

    private static void pinModuleLevels() {
        KuvaTestKit.override(ModConfig.KUVA_LICH.enableModuleLevelSystem, true);
        KuvaTestKit.override(ModConfig.KUVA_LICH.moduleMaxLevel, 10);
    }

    // ==================== 玩家数据 ====================

    /** 和 Forge 的 PlayerDataGoldenTests 填的一样，两端的逻辑值应当一字不差 */
    static void fill(ServerPlayer p) {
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
            KuvaItemData.updateSub(mods[i], "kuvalich_modules", t -> t.putInt("ModuleLevel", level));
        }
        setModules(m, mods);
        ItemStack eph = EphemeraItem.create(EphemeraType.COIL, "poison", "Vesk Arru");
        EphemeraItem.setColors(eph, 0x123456, 0x654321);
        m.setEphemera(eph);
        PlayerLedger.setInbox(p, List.of(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 70)));
        CompoundTag finale = new CompoundTag();
        finale.putInt("generation", 3);
        finale.putBoolean("convert", false);
        PlayerLedger.putFinaleTag(p, finale);
        CompoundTag ally = new CompoundTag();
        ally.putInt("generation", 2);
        ally.putString("name", "Hes Mira");
        PlayerLedger.setAllies(p, List.of(ally));
        PlayerLedger.setActiveAlly(p, 2);
        PlayerLedger.setAllyCooldownUntil(p, 123456L);
        KuvaPlayerData.get().persistedForWrite(p).putBoolean(GUIDE_FLAG, true);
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

    private static void onlyRead(ServerPlayer p) {
        RequiemGateMenu menu = new RequiemGateMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = menu;
        p.doCloseContainer();
        PlayerLedger.getFinale(p);
        PlayerLedger.hasFinale(p);
        PlayerLedger.getInbox(p);
        PlayerLedger.inboxCount(p);
        PlayerLedger.getAllies(p);
        PlayerLedger.getActiveAlly(p);
        PlayerLedger.getAllyCooldownUntil(p);
    }

    private static RequiemCard card(Player p) {
        return KuvaTestKit.require(KuvaPlayerData.get().card(p), () -> new IllegalStateException("玩家身上没有安魂卡数据"));
    }

    private static WarframeModules modules(Player p) {
        return KuvaTestKit.require(KuvaPlayerData.get().modules(p), () -> new IllegalStateException("玩家身上没有战甲数据"));
    }

    /** 一个玩家身上本模组的数据和背包，按逻辑值写 */
    static void exportPlayer(LogicText out, String who, Player p) {
        out.line("== " + who + " 安魂卡");
        out.tree("", card(p).serializeNBT(p.level().registryAccess()));
        out.line("== " + who + " 战甲");
        out.tree("", modules(p).serializeNBT(p.level().registryAccess()));
        out.line("== " + who + " 死亡保留");
        out.tree("", KuvaPlayerData.get().persistedRead(p));
        out.line("== " + who + " 其余自定义数据");
        // Forge 的 getPersistentData 根上挂着死亡保留那棵，上面已经写过
        CompoundTag rest = KuvaPlayerData.get().volatileData(p).copy();
        rest.remove("PlayerPersisted");
        out.tree("", rest);
        out.line("== " + who + " 背包");
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty()) {
                out.kv("背包 " + i, LogicText.item(s));
            }
        }
        for (int i = 0; i < p.getEnderChestInventory().getContainerSize(); i++) {
            ItemStack s = p.getEnderChestInventory().getItem(i);
            if (!s.isEmpty()) {
                out.kv("末影箱 " + i, LogicText.item(s));
            }
        }
    }

    @GameTest(template = "empty", batch = PLAYERS, timeoutTicks = 40)
    public static void playerDataLogic(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer full = KuvaTestKit.player(h);
        ServerPlayer empty = KuvaTestKit.player(h);
        fill(full);
        onlyRead(empty);

        LogicText logic = new LogicText("PlayerDataLogic").alias(full.getUUID(), "玩家满").alias(empty.getUUID(), "玩家空");
        exportPlayer(logic, "满", full);
        exportPlayer(logic, "空", empty);
        logic.write(server);

        if (Services.testing().loader() == TestPlatform.Loader.FABRIC) {
            fabricRaw(h, full, empty);
        }
        h.succeed();
    }

    /** Fabric 的玩家数据原始金样：存档里的 {@code KuvaLich} 子树，读回再存、以及基准存档读回再存，子树都不变 */
    private static void fabricRaw(GameTestHelper h, ServerPlayer full, ServerPlayer empty) {
        MinecraftServer server = h.getLevel().getServer();
        CompoundTag fullTag = full.saveWithoutId(new CompoundTag());
        CompoundTag emptyTag = empty.saveWithoutId(new CompoundTag());
        GoldenText out = new GoldenText("PlayerDataGolden").alias(full.getUUID(), "玩家满").alias(empty.getUUID(), "玩家空");
        dumpFabric(out, "满", fullTag);
        dumpFabric(out, "空", emptyTag);
        out.write(server);
        writeSnbt(server, "kuvalich-golden", "PlayerDataGolden_full.snbt", fullTag);
        writeSnbt(server, "kuvalich-golden", "PlayerDataGolden_empty.snbt", emptyTag);

        for (CompoundTag saved : new CompoundTag[]{fullTag, emptyTag}) {
            CompoundTag again = reload(h, full, saved);
            h.assertTrue(same(saved, again, "KuvaLich"),
                    "存档读回再存，KuvaLich 子树应当不变\n前 " + saved.get("KuvaLich") + "\n后 " + again.get("KuvaLich"));
        }
        Path base = server.getServerDirectory().resolve("kuvalich-golden-base");
        for (String f : new String[]{"PlayerDataGolden_full.snbt", "PlayerDataGolden_empty.snbt"}) {
            Path old = base.resolve(f);
            if (!Files.exists(old)) {
                continue;
            }
            CompoundTag oldTag = readSnbt(h, old);
            if (!oldTag.getCompound(PlayerDataIO.ROOT).contains(PlayerDataIO.DATA_VERSION)) {
                // 1.20.1 Fabric 版存的：键名一样，物品格式不一样，子树逐字比不了。比读出来的逻辑值：
                // 和这一版刚造的同一份数据一样，读进来存一遍再读也一样
                ServerPlayer like = f.contains("full") ? full : empty;
                ServerPlayer first = loadAs(h, like, upgraded(oldTag));
                ServerPlayer second = loadAs(h, like, first.saveWithoutId(new CompoundTag()));
                String want = logicOf(like);
                String got = logicOf(first);
                h.assertTrue(want.equals(got), "1.20.1 基准存档 " + f + " 读出来的逻辑值和这一版不一样\n这一版\n" + want + "\n读出来\n" + got);
                h.assertTrue(want.equals(logicOf(second)), "1.20.1 基准存档 " + f + " 读进来存一遍再读，逻辑值变了");
                h.assertTrue(!first.saveWithoutId(new CompoundTag()).getCompound(PlayerDataIO.ROOT).contains(PlayerDataIO.LEGACY_RAW),
                        "1.20.1 基准存档 " + f + " 整棵读不出");
                LogUtil.info("LogicGoldenTests 1.20.1 基准存档 " + f + " 读出来的逻辑值一致");
                continue;
            }
            CompoundTag again = reload(h, full, oldTag);
            h.assertTrue(same(oldTag, again, "KuvaLich"),
                    "基准存档 " + f + " 读回再存丢了东西\n旧 " + oldTag.get("KuvaLich") + "\n新 " + again.get("KuvaLich"));
            LogUtil.info("LogicGoldenTests 基准存档 " + f + " 读回再存一致");
        }
    }

    private static void dumpFabric(GoldenText out, String who, CompoundTag saved) {
        out.line("== " + who + " KuvaLich" + (saved.contains("KuvaLich") ? "" : "（没有）"));
        CompoundTag root = saved.getCompound("KuvaLich");
        for (String k : root.getAllKeys().stream().sorted().toList()) {
            out.line(k + " = " + root.get(k));
        }
    }

    private static CompoundTag reload(GameTestHelper h, ServerPlayer like, CompoundTag saved) {
        ServerPlayer back = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), like.getGameProfile(), ClientInformation.createDefault());
        // 同 UUID 的新对象会把在线那位的进度绑走，解锁配方时往空连接发包、测试服崩掉；绑回去
        like.getAdvancements().setPlayer(like);
        back.load(saved);
        return back.saveWithoutId(new CompoundTag());
    }

    private static ServerPlayer loadAs(GameTestHelper h, ServerPlayer like, CompoundTag saved) {
        ServerPlayer back = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), like.getGameProfile(), ClientInformation.createDefault());
        back.load(saved);
        like.getAdvancements().setPlayer(like);
        return back;
    }

    private static String logicOf(ServerPlayer p) {
        LogicText t = new LogicText("-").alias(p.getUUID(), "玩家");
        exportPlayer(t, "玩家", p);
        return t.text();
    }

    private static boolean same(CompoundTag a, CompoundTag b, String key) {
        Tag x = a.get(key);
        Tag y = b.get(key);
        return x == null ? y == null : x.equals(y);
    }

    private static void writeSnbt(MinecraftServer server, String dir, String file, CompoundTag tag) {
        try {
            Path d = server.getServerDirectory().resolve(dir);
            Files.createDirectories(d);
            Files.writeString(d.resolve(file), NbtUtils.structureToSnbt(tag), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    private static CompoundTag readSnbt(GameTestHelper h, Path file) {
        try {
            return NbtUtils.snbtToStructure(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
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
        ServerPlayer p = KuvaTestKit.player(h);
        p.getInventory().clearContent();
        p.getEnderChestInventory().clearContent();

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

        PlayerLedger.setInbox(p, List.of(new ItemStack(Items.DIAMOND, 3), weapon(KuvaLichItems.PENNANT.get(), 55)));
        Finale finale = new Finale(4, 778899L, "Hes Mira", 3, 2, 45, "melee", "coil",
                List.of(new ItemStack(KuvaLichItems.KUVA.get(), 120), new ItemStack(KuvaLichItems.RIVEN_SLIVER.get())),
                List.of(weapon(KuvaLichItems.VITRICA.get(), 35)), "minecraft:overworld", 10.5D, 64.0D, -3.5D);
        PlayerLedger.setFinale(p, finale);
        KuvaPlayerData.get().persistedForWrite(p).putBoolean(GUIDE_FLAG, true);

        List<ItemStack> loose = new ArrayList<>();
        loose.add(fullWeapon());
        loose.addAll(enchanted());
        loose.add(ephemera());
        loose.add(weaponRiven());
        loose.add(named());
        BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(Reference.MOD_ID)).sorted()
                .forEach(id -> loose.add(BuiltInRegistries.ITEM.get(id).getDefaultInstance()));
        p.setItemSlot(EquipmentSlot.CHEST, enchant(Items.IRON_CHESTPLATE, KuvaLichEnchantments.ESCORT, 2));
        p.setItemSlot(EquipmentSlot.FEET, enchant(Items.IRON_BOOTS, KuvaLichEnchantments.DEATH_RESISTANCE, 3));
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(KuvaLichItems.KUVA.get(), 5));
        int next = 0;
        int idx = 0;
        // 主背包 0~35，末影箱 27 格，剩下的进潜影盒
        while (idx < loose.size() && next < 36) {
            p.getInventory().setItem(next++, loose.get(idx++));
        }
        int ender = 0;
        while (idx < loose.size() && ender < 26) {
            p.getEnderChestInventory().setItem(ender++, loose.get(idx++));
        }
        if (idx < loose.size()) {
            List<ItemStack> items = new ArrayList<>();
            for (int slot = 0; idx < loose.size() && slot < 27; slot++) {
                items.add(loose.get(idx++));
            }
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            p.getEnderChestInventory().setItem(ender, box);
        }
        h.assertTrue(idx == loose.size(), "全套存档放不下：还剩 " + (loose.size() - idx) + " 件");

        CompoundTag saved = p.saveWithoutId(new CompoundTag());
        // structureToSnbt 会往传进去的标签里塞 data / palette，给副本
        writeSnbt(h.getLevel().getServer(), "kuvalich-golden", "SaveFixture_player.snbt", saved.copy());
        try {
            Path d = h.getLevel().getServer().getServerDirectory().resolve("kuvalich-golden");
            NbtIo.writeCompressed(saved, d.resolve("SaveFixture_player.dat"));
        } catch (IOException e) {
            throw new IllegalStateException("写不了 SaveFixture_player.dat", e);
        }
        LogicText out = new LogicText("SaveFixture_player").alias(p.getUUID(), "玩家");
        exportPlayer(out, "玩家", p);
        out.write(h.getLevel().getServer());
        h.succeed();
    }

    /**
     * 服务端目录下 {@code kuvalich-saves-in/} 里的玩家存档（{@code <名字>.snbt} 或 {@code .dat}）逐个读进新玩家对象，
     * 按逻辑值导出到 {@code kuvalich-logic/save_<名字>.txt}；再存一遍、读进另一个对象再导出，两次要相同。
     * 目录不在就什么都不做。
     */
    @GameTest(template = "empty", batch = SAVES, timeoutTicks = 40)
    public static void saveReadback(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Path in = server.getServerDirectory().resolve("kuvalich-saves-in");
        if (!Files.isDirectory(in)) {
            h.succeed();
            return;
        }
        List<Path> files;
        try (Stream<Path> s = Files.list(in)) {
            files = s.filter(f -> f.toString().endsWith(".snbt") || f.toString().endsWith(".dat")).sorted().toList();
        } catch (IOException e) {
            throw new IllegalStateException("列不了 " + in, e);
        }
        List<String> bad = new ArrayList<>();
        for (Path f : files) {
            String name = f.getFileName().toString().replaceAll("\\.(snbt|dat)$", "");
            CompoundTag tag;
            try {
                tag = f.toString().endsWith(".dat") ? NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap()) : readSnbt(h, f);
            } catch (IOException e) {
                throw new IllegalStateException("读不了 " + f, e);
            }
            ServerPlayer first = loaded(h, upgraded(tag));
            LogicText a = new LogicText("save_" + name).alias(first.getUUID(), "玩家");
            exportPlayer(a, "玩家", first);
            a.write(server);
            ServerPlayer second = loaded(h, first.saveWithoutId(new CompoundTag()));
            LogicText b = new LogicText("save_" + name).alias(second.getUUID(), "玩家");
            exportPlayer(b, "玩家", second);
            if (!a.text().equals(b.text())) {
                bad.add(name);
                writeText(server, "save_" + name + ".again.txt", b.text());
            }
        }
        h.assertTrue(bad.isEmpty(), "这些存档读进来存一遍再读，逻辑值变了：" + bad);
        h.succeed();
    }

    /**
     * 原版读玩家档那样过一遍修复器。这个目录只放 1.20.1 存的档，档里没写版本的按 1.20.1 算；
     * 读进来再存出来的那份不经过这里（saveWithoutId 不写版本，再修一遍会把新格式当旧的改）
     */
    private static CompoundTag upgraded(CompoundTag tag) {
        int version = NbtUtils.getDataVersion(tag, KuvaStackIO.LEGACY_DATA_VERSION);
        return DataFixTypes.PLAYER.updateToCurrentVersion(DataFixers.getDataFixer(), tag, version);
    }

    private static ServerPlayer loaded(GameTestHelper h, CompoundTag tag) {
        // 档里的 UUID 原样用，别名才对得上
        java.util.UUID id = tag.hasUUID("UUID") ? tag.getUUID("UUID") : java.util.UUID.randomUUID();
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new com.mojang.authlib.GameProfile(id, "kl_save"), ClientInformation.createDefault());
        p.load(tag);
        return p;
    }

    private static void writeText(MinecraftServer server, String file, String text) {
        try {
            Files.createDirectories(LogicText.dir(server));
            Files.writeString(LogicText.dir(server).resolve(file), text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + file, e);
        }
    }

    // ==================== 伤害结算表 ====================

    private static final float HP = 1000.0F;

    /** 不暴击、不触发元素、伤害 ×3 的开光铁剑 */
    private static ItemStack panel(double crit, double critMult) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        CompoundTag base = new CompoundTag();
        base.putDouble("damage", 3.0D);
        base.putDouble("criticalStrikeProbability", crit);
        base.putDouble("criticalStrikeMultiplier", critMult);
        base.putDouble("triggerChance", 0.0D);
        KuvaItemData.update(sword, t -> t.put(WEAPON_MODULES, base));
        return sword;
    }

    private static ItemStack panelWithCard() {
        ItemStack s = panel(0.0D, 1.0D);
        ListTag list = new ListTag();
        list.add(KuvaStackIO.save(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage", 1.2D, 0), KuvaTestKit.registries()));
        for (int i = 1; i < 8; i++) {
            list.add(KuvaStackIO.save(ItemStack.EMPTY, KuvaTestKit.registries()));
        }
        KuvaItemData.updateSub(s, WEAPON_MODULES, b -> b.put("modules", list));
        return s;
    }

    private static ItemStack kuvaWeapon() {
        ItemStack s = weapon(KuvaLichItems.GRAM_PRIME.get(), 60);
        KuvaItemData.updateSub(s, WEAPON_MODULES, base -> {
            base.putDouble("criticalStrikeProbability", 0.0D);
            base.putDouble("triggerChance", 0.0D);
        });
        return s;
    }

    private record Weapon(String name, Supplier<ItemStack> stack, boolean halfHp) {
    }

    private record Target(String name, Consumer<LivingEntity> setup, boolean zombie) {
    }

    private static <T extends Mob> T dummy(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = h.spawn(type, at);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
        mob.setHealth(HP);
        return mob;
    }

    private static String hit(LivingEntity target, DamageSource src, float amount) {
        float hp = target.getHealth();
        float abs = target.getAbsorptionAmount();
        boolean in = target.hurt(src, amount);
        return "伤害 " + amount + " | 打进 " + in + " | 扣血 " + (hp - target.getHealth())
                + " | 扣吸收 " + (abs - target.getAbsorptionAmount());
    }

    @GameTest(template = "empty", batch = DAMAGE, timeoutTicks = 200)
    public static void damageTable(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        ServerPlayer shielded = KuvaTestKit.player(h);
        ServerPlayer resist = KuvaTestKit.player(h);
        // 新进服的玩家前 60 tick 不吃伤害
        h.runAfterDelay(65, () -> {
            LogicText out = new LogicText("DamageTable");
            Vec3 at = new Vec3(1.5D, 1.0D, 1.5D);
            List<Weapon> weapons = List.of(
                    new Weapon("空手", () -> ItemStack.EMPTY, false),
                    new Weapon("铁剑", () -> new ItemStack(Items.IRON_SWORD), false),
                    new Weapon("面板×3", () -> panel(0.0D, 1.0D), false),
                    new Weapon("面板+先攻I", () -> {
                        ItemStack s = panel(0.0D, 1.0D);
                        KuvaTestKit.enchant(s, KuvaLichEnchantments.FIRST_STRIKE, 1);
                        return s;
                    }, false),
                    new Weapon("面板+致命III 目标半血", () -> {
                        ItemStack s = panel(0.0D, 1.0D);
                        KuvaTestKit.enchant(s, KuvaLichEnchantments.LETHAL, 3);
                        return s;
                    }, true),
                    new Weapon("面板必暴击×2", () -> panel(1.0D, 2.0D), false),
                    new Weapon("面板+近战伤害卡", LogicGoldenTests::panelWithCard, false),
                    new Weapon("格拉姆Prime 60级", LogicGoldenTests::kuvaWeapon, false));
            List<Target> targets = List.of(
                    new Target("猪", e -> {
                    }, false),
                    new Target("僵尸", e -> {
                    }, true),
                    new Target("僵尸+铁胸甲", e -> e.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)), true),
                    new Target("僵尸+吸收4", e -> AbsorptionShield.grant(e, 4.0F), true));
            for (Weapon w : weapons) {
                for (Target t : targets) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, w.stack().get());
                    LivingEntity e = t.zombie() ? dummy(h, EntityType.ZOMBIE, at) : dummy(h, EntityType.PIG, at);
                    t.setup().accept(e);
                    if (w.halfHp()) {
                        e.setHealth(HP / 2.0F);
                    }
                    out.line(w.name() + " → " + t.name() + " | " + hit(e, p.damageSources().playerAttack(p), 10.0F));
                    e.discard();
                }
            }

            // 无敌帧：同一 tick 连打三下，第二下比第一下小、第三下比第一下大
            for (Weapon w : List.of(weapons.get(0), weapons.get(2))) {
                p.setItemInHand(InteractionHand.MAIN_HAND, w.stack().get());
                LivingEntity e = dummy(h, EntityType.PIG, at);
                float[] seq = {10.0F, 5.0F, 15.0F};
                for (int i = 0; i < seq.length; i++) {
                    out.line(w.name() + " → 猪 无敌帧第 " + (i + 1) + " 下 | " + hit(e, p.damageSources().playerAttack(p), seq[i]));
                }
                e.discard();
            }

            // 不是玩家打的
            p.setItemInHand(InteractionHand.MAIN_HAND, panel(0.0D, 1.0D));
            Mob zombie = dummy(h, EntityType.ZOMBIE, new Vec3(3.5D, 1.0D, 3.5D));
            zombie.setItemSlot(EquipmentSlot.MAINHAND, panel(0.0D, 1.0D));
            for (Target t : List.of(targets.get(0), targets.get(2))) {
                LivingEntity e = t.zombie() ? dummy(h, EntityType.ZOMBIE, at) : dummy(h, EntityType.PIG, at);
                t.setup().accept(e);
                out.line("僵尸拿面板剑 → " + t.name() + " | " + hit(e, p.damageSources().mobAttack(zombie), 10.0F));
                e.discard();
            }
            zombie.discard();
            LivingEntity g = dummy(h, EntityType.PIG, at);
            out.line("通用伤害 → 猪 | " + hit(g, g.damageSources().generic(), 10.0F));
            g.discard();
            LivingEntity shot = dummy(h, EntityType.PIG, at);
            Arrow arrow = new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
            out.line("玩家的箭（手持面板剑）→ 猪 | " + hit(shot, p.damageSources().arrow(arrow, p), 10.0F));
            shot.discard();
            arrow.discard();

            // 目标身上的附魔
            for (boolean fullHp : new boolean[]{true, false}) {
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                LivingEntity e = dummy(h, EntityType.ZOMBIE, at);
                e.setItemSlot(EquipmentSlot.CHEST, enchant(Items.IRON_CHESTPLATE, KuvaLichEnchantments.ESCORT, 3));
                if (!fullHp) {
                    e.setHealth(HP - 1.0F);
                }
                out.line("空手 → 僵尸+护送III胸甲 " + (fullHp ? "满血" : "差 1 血") + " | " + hit(e, p.damageSources().playerAttack(p), 10.0F));
                e.discard();
            }

            // 玩家挨打：战甲护盾（吸收）、摔落减免、死亡抵抗
            ItemStack shield = module(KuvaLichItems.WARFRAME_RARE_MODULE.get(), "redirection", "shield", 1.0D, 0);
            ItemStack fall = module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "streamline", "fallProtection", 0.5D, 0);
            modules(shielded).setOne(shield);
            modules(shielded).setTwo(fall);
            // 1.21.1 的吸收值夹在最大吸收量属性上，直接设会是 0，照护盾的写法先抬上限
            AbsorptionShield.grant(shielded, 6.0F);
            shielded.setHealth(20.0F);
            // 生物打玩家按难度缩放，两端测试服的难度不一样，这里用通用伤害
            out.line("通用 4 → 玩家（护盾卡、吸收6）| " + hit(shielded, shielded.damageSources().generic(), 4.0F));
            shielded.invulnerableTime = 0;
            shielded.setAbsorptionAmount(0.0F);
            out.line("摔落 → 玩家（摔落减免卡）| " + hit(shielded, shielded.damageSources().fall(), 8.0F));
            resist.setItemSlot(EquipmentSlot.FEET, enchant(Items.IRON_BOOTS, KuvaLichEnchantments.DEATH_RESISTANCE, 3));
            resist.giveExperiencePoints(5000);
            resist.setHealth(10.0F);
            int xp0 = resist.totalExperience;
            out.line("通用 15 → 玩家（死亡抵抗III、10 血）| " + hit(resist, resist.damageSources().generic(), 15.0F)
                    + " | 扣经验 " + (xp0 - resist.totalExperience));

            // 真的挥一下（Player.attack，满蓄力）
            for (Weapon w : List.of(weapons.get(0), weapons.get(2), weapons.get(7))) {
                p.setItemInHand(InteractionHand.MAIN_HAND, w.stack().get());
                LivingEntity e = dummy(h, EntityType.PIG, new Vec3(1.5D, 1.0D, 2.5D));
                fullCharge(p);
                float hp = e.getHealth();
                p.attack(e);
                out.line("挥击 " + w.name() + " → 猪 | 扣血 " + (hp - e.getHealth()));
                e.discard();
            }
            h.getLevel().getEntitiesOfClass(Mob.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(16.0D)).forEach(Entity::discard);
            out.write(h.getLevel().getServer());
            h.succeed();
        });
    }

    private static void fullCharge(Player p) {
        try {
            Field f = LivingEntity.class.getDeclaredField("attackStrengthTicker");
            f.setAccessible(true);
            f.setInt(p, 1000);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("改不了蓄力", e);
        }
    }

    // ==================== 自带总线的监听表 ====================

    /**
     * 自带总线上登记的全部监听，格式同 {@code KuvaBus.dump()}（listenerdump 在 1.20.1 专用服上导出的 ownbus 快照也是这个），
     * 测试自己挂的监听去掉。单独一个 batch，别的测试临时挂的监听不会混进来。
     */
    @GameTest(template = "empty", batch = BUS, timeoutTicks = 20)
    public static void listenerTable(GameTestHelper h) {
        LogicText out = new LogicText("Listeners");
        for (String line : KuvaBus.dump()) {
            if (!line.contains(".gametest.")) {
                out.line(line);
            }
        }
        out.write(h.getLevel().getServer());
        h.succeed();
    }

    // ==================== 实体与经验 ====================

    @GameTest(template = "empty", batch = ENTITIES, timeoutTicks = 100)
    public static void entityAndExperience(GameTestHelper h) {
        LogicText out = new LogicText("EntityExperience");
        ServerLevel level = h.getLevel();
        List<EntityType<? extends LivingEntity>> types = List.of(KuvaLichEntities.KUVA_SLAVE.get(),
                KuvaLichEntities.KUVA_MASTER.get(), KuvaLichEntities.KUVA_LARVLING.get(), EntityType.ZOMBIE, EntityType.PIG);
        for (EntityType<? extends LivingEntity> type : types) {
            LivingEntity e = type.create(level);
            h.assertTrue(e != null, "造不出 " + type);
            float half = e.getMaxHealth() / 2.0F;
            e.setHealth(half);
            MobEffects.HEAL.value().applyInstantenousEffect(null, null, e, 0, 1.0D);
            float healed = e.getHealth() - half;
            out.line(BuiltInRegistries.ENTITY_TYPE.getKey(type) + " | 亡灵 " + e.getType().is(EntityTypeTags.UNDEAD)
                    + " | 水下呼吸 " + e.canBreatheUnderwater()
                    + " | 瞬间治疗 " + (healed > 0 ? "加血" : healed < 0 ? "扣血" : "不变"));
            e.discard();
        }

        // 挖矿经验：矿石本身的经验是随机的，这里在最前面钉成 60（本来就是 0 的不动），看两个附魔怎么改
        ServerPlayer p = KuvaTestKit.player(h);
        KuvaTestKit.openArena(h, 0, 4, 0, 4);
        BlockPos rel = new BlockPos(2, 0, 2);
        BlockPos abs = h.absolutePos(rel);
        int[] last = {-1};
        // 钉在 HIGH 档最前面：开发环境的 Curios 在 Forge 的 HIGHEST 档按时运把经验重抽一遍，钉在 HIGHEST 会被它盖掉
        KuvaEventBus.Handle pin = KuvaBus.get().on(BlockExperienceEvent.class, EventPriority.HIGH, false, -1000, e -> {
            if (e.getPos().equals(abs) && e.getDroppedExperience() > 0) {
                e.setDroppedExperience(60);
            }
        });
        // 事件里最后的数：排在灭骸附魔（LOWEST、order 1）之后
        KuvaEventBus.Handle probe = KuvaBus.get().on(BlockExperienceEvent.class, EventPriority.LOWEST, true, 1000, e -> {
            if (e.getPos().equals(abs)) {
                last[0] = e.getDroppedExperience();
            }
        });
        try {
            out.kv("expMultiplier", ModConfig.KUVA_LICH.expMultiplier.get());
            List<ItemStack> tools = new ArrayList<>();
            tools.add(new ItemStack(Items.DIAMOND_PICKAXE));
            tools.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.REQUIEM_DESTROYED, 1));
            tools.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.EXPERIENCE_COLLECTOR, 1));
            tools.add(enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.EXPERIENCE_COLLECTOR, 3));
            ItemStack both = enchant(Items.DIAMOND_PICKAXE, KuvaLichEnchantments.REQUIEM_DESTROYED, 1);
            KuvaTestKit.enchant(both, KuvaLichEnchantments.EXPERIENCE_COLLECTOR, 2);
            tools.add(both);
            ItemStack silk = enchant(Items.DIAMOND_PICKAXE, Enchantments.SILK_TOUCH, 1);
            KuvaTestKit.enchant(silk, KuvaLichEnchantments.EXPERIENCE_COLLECTOR, 2);
            tools.add(silk);
            for (ItemStack tool : tools) {
                h.setBlock(rel, KuvaLichBlocks.REQUIEM_ORE.get());
                p.setItemInHand(InteractionHand.MAIN_HAND, tool);
                p.gameMode.destroyBlock(abs);
                AABB box = new AABB(abs).inflate(3.0D);
                // 同值的球会合并成一个、只加内部 count，getValue 只算一份；count 没有访问器，从存档里取
                int xp = h.getLevel().getEntitiesOfClass(ExperienceOrb.class, box).stream().mapToInt(o -> {
                    CompoundTag t = o.saveWithoutId(new CompoundTag());
                    return t.getShort("Value") * Math.max(1, t.getInt("Count"));
                }).sum();
                out.line("安魂矿 " + LogicText.item(tool) + " | 方块还在 " + !h.getLevel().getBlockState(abs).isAir()
                        + " | 事件里 " + last[0] + " | 掉出经验 " + xp);
                last[0] = -1;
                h.getLevel().getEntitiesOfClass(ExperienceOrb.class, box).forEach(Entity::discard);
                h.getLevel().getEntitiesOfClass(ItemEntity.class, box).forEach(Entity::discard);
                h.setBlock(rel, Blocks.AIR);
            }
        } finally {
            pin.run();
            probe.run();
        }

        // 生物 tick：一只僵尸跟着世界 tick 一次，自带总线的监听收到几次；取消以后 tickCount 涨不涨。
        // tickCount 是世界在调 tick() 之前加的，手动调 tick() 看不出来，所以按测试的 tick 往后数
        Mob zombie = h.spawn(EntityType.ZOMBIE, new Vec3(1.5D, 1.0D, 1.5D));
        zombie.setNoAi(true);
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
            before[0] = zombie.tickCount;
        });
        h.runAfterDelay(3, () -> {
            out.line("僵尸跟着世界 tick 一次 | 监听收到 " + seen[0] + " 次 | tickCount +" + (zombie.tickCount - before[0]));
            cancel[0] = KuvaBus.on(EntityTickEvent.Pre.class, EventPriority.HIGHEST, false, e -> {
                if (e.getEntity() == zombie) {
                    e.setCanceled(true);
                }
            });
            seen[0] = 0;
            before[0] = zombie.tickCount;
        });
        h.runAfterDelay(4, () -> {
            cancel[0].run();
            count.run();
            out.line("僵尸跟着世界 tick 一次（取消）| 监听收到 " + seen[0] + " 次 | tickCount +" + (zombie.tickCount - before[0]));
            zombie.discard();
            out.write(h.getLevel().getServer());
            h.succeed();
        });
    }

    @AfterBatch(batch = ITEMS)
    public static void afterItems(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = PLAYERS)
    public static void afterPlayers(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = DAMAGE)
    public static void afterDamage(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = ENTITIES)
    public static void afterEntities(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = SAVES)
    public static void afterSaves(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
