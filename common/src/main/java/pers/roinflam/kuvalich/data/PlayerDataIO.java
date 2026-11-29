package pers.roinflam.kuvalich.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.List;

/**
 * 玩家档里本模组那一块的存读，只动 NBT，不碰玩家对象。存在玩家 NBT 的 {@code KuvaLich} 键下：
 * {@code DataVersion}、{@code requiem_card}、{@code warframe_modules}、{@code persisted}（写过才有）、
 * {@code legacy}、{@code legacy_raw}（有才写）。
 *
 * <p>读档时按这个顺序找：有 {@code KuvaLich} 就读它（1.20.1 Fabric 版存的也是这个键，没有 {@code DataVersion}）；
 * 没有就看 1.20.1 Forge 版存的 {@code ForgeCaps} 和 {@code ForgeData.PlayerPersisted}；都没有是新玩家。
 * 两个加载器都不认 Forge 的这两个键，第一次存档后它们就没了，导入只有这一次机会，所以导入代码不能删：
 * 离线的玩家可能几个月后才登录。</p>
 *
 * <p>从 1.20.1 导进来时，固定格子（安魂卡三格、没收物品、战甲 9 格和幻纹格）里读不出的那条挪进 {@code legacy}，
 * 一条一项、记着来源，格子空出来；收件箱、终结账里的照旧原样留在原位。之后每次读档把 {@code legacy} 逐条再读一次，
 * 读出来的一律放进收件箱，不回原格（原格可能已经放了新东西），放进去一条删一条。</p>
 *
 * <p>整棵结构读不出（类型不对、读的时候抛异常）时什么都不导，整棵原样放进 {@code legacy_raw}，这个人按新玩家开始，
 * 以后也不再自动重试：那时他已经有了新进度，再整棵导一次会盖掉新进度、东西发两遍。原始数据一直留在玩家档里，人工处理。</p>
 */
public final class PlayerDataIO {

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    public static final String ROOT = "KuvaLich";
    public static final String DATA_VERSION = "DataVersion";
    public static final String CARD = "requiem_card";
    public static final String MODULES = "warframe_modules";
    public static final String PERSISTED = "persisted";
    public static final String LEGACY = "legacy";
    public static final String LEGACY_RAW = "legacy_raw";

    // 1.20.1 Forge 版的键：能力在 ForgeCaps 下，死亡后保留的那棵在 ForgeData.PlayerPersisted 下
    static final String FORGE_CAPS = "ForgeCaps";
    static final String FORGE_CARD = "kuvalich:requiem_card";
    static final String FORGE_MODULES = "kuvalich:warframe_modules";
    static final String FORGE_DATA = "ForgeData";
    static final String FORGE_PERSISTED = "PlayerPersisted";
    // PlayerPersisted 下只搬这两项，别的模组放在里面的不动
    static final String LEDGER_ROOT = "kuvalich";
    static final String GUIDEBOOK_GIVEN = "kuvalich:guidebook_v2_given";
    static final String INBOX = "inbox";

    // 安魂卡、战甲模组两棵里放物品的固定位置，和 RequiemCard / WarframeModules 的存档键一致
    private static final String[] CARD_SLOTS = {"oneCard", "twoCard", "threeCard"};
    private static final String CONFISCATED = "confiscatedItems";
    private static final String[] MODULE_SLOTS = {"one", "two", "three", "four", "five", "six", "seven", "eight", "ephemera"};

    private PlayerDataIO() {
    }

    /**
     * 读出来的几块，都是副本。{@code card} / {@code modules} 为 null 时那份数据保持默认值。
     *
     * @param source 原始的那棵（出错时整棵放进 {@code legacy_raw} 用）；新玩家是 null
     */
    public record Parts(@Nullable CompoundTag card, @Nullable CompoundTag modules, @Nullable CompoundTag persisted,
                        ListTag legacy, @Nullable CompoundTag legacyRaw, @Nullable CompoundTag source) {

        static Parts empty(ListTag legacy, @Nullable CompoundTag legacyRaw) {
            return new Parts(null, null, null, legacy, legacyRaw, null);
        }

        /** 后面读这几块又出了错：什么都不导，整棵记进 legacy_raw */
        public Parts failed(String who, String why) {
            if (source == null) {
                return this;
            }
            LOGGER.error("{} 的玩家数据读不出（{}），按新玩家开始，原始数据整棵留在 {}.{}：{}", who, why, ROOT, LEGACY_RAW, source);
            return empty(new ListTag(), source.copy());
        }
    }

    public static Parts read(CompoundTag playerTag, HolderLookup.Provider regs, String who) {
        Parts parts;
        if (playerTag.contains(ROOT)) {
            parts = readRoot(playerTag, regs, who);
        } else {
            parts = readForge(playerTag, regs, who);
        }
        return retryLegacy(parts, regs, who);
    }

    private static Parts readRoot(CompoundTag playerTag, HolderLookup.Provider regs, String who) {
        Tag rawRoot = playerTag.get(ROOT);
        CompoundTag source = wrap("KuvaLich", -1, rawRoot);
        try {
            if (!(rawRoot instanceof CompoundTag root)) {
                return failed(source, who, ROOT + " 不是 compound");
            }
            CompoundTag card = optionalCompound(root, CARD);
            CompoundTag modules = optionalCompound(root, MODULES);
            CompoundTag persisted = optionalCompound(root, PERSISTED);
            ListTag legacy = root.getList(LEGACY, Tag.TAG_COMPOUND).copy();
            CompoundTag legacyRaw = root.contains(LEGACY_RAW, Tag.TAG_COMPOUND) ? root.getCompound(LEGACY_RAW).copy() : null;
            int dv = root.contains(DATA_VERSION, Tag.TAG_ANY_NUMERIC) ? root.getInt(DATA_VERSION) : KuvaStackIO.LEGACY_DATA_VERSION;
            source = wrap("KuvaLich", dv, root);
            if (!root.contains(DATA_VERSION)) {
                // 1.20.1 Fabric 版存的
                harvest(card, modules, legacy, KuvaStackIO.LEGACY_DATA_VERSION, regs, who);
            }
            return new Parts(card, modules, persisted, legacy, legacyRaw, source);
        } catch (BadStructure | RuntimeException e) {
            return failed(source, who, String.valueOf(e.getMessage()));
        }
    }

    private static Parts readForge(CompoundTag playerTag, HolderLookup.Provider regs, String who) {
        Tag caps = playerTag.get(FORGE_CAPS);
        Tag forgeData = playerTag.get(FORGE_DATA);
        Tag oldCard = caps instanceof CompoundTag c ? c.get(FORGE_CARD) : null;
        Tag oldModules = caps instanceof CompoundTag c ? c.get(FORGE_MODULES) : null;
        Tag oldPersisted = forgeData instanceof CompoundTag d ? d.get(FORGE_PERSISTED) : null;
        Tag oldLedger = oldPersisted instanceof CompoundTag p ? p.get(LEDGER_ROOT) : null;
        Tag oldGuide = oldPersisted instanceof CompoundTag p ? p.get(GUIDEBOOK_GIVEN) : null;
        if (oldCard == null && oldModules == null && oldLedger == null && oldGuide == null) {
            return Parts.empty(new ListTag(), null);
        }

        CompoundTag picked = new CompoundTag();
        CompoundTag pickedCaps = new CompoundTag();
        putIfPresent(pickedCaps, FORGE_CARD, oldCard);
        putIfPresent(pickedCaps, FORGE_MODULES, oldModules);
        if (!pickedCaps.isEmpty()) {
            picked.put(FORGE_CAPS, pickedCaps);
        }
        CompoundTag pickedPersisted = new CompoundTag();
        putIfPresent(pickedPersisted, LEDGER_ROOT, oldLedger);
        putIfPresent(pickedPersisted, GUIDEBOOK_GIVEN, oldGuide);
        if (!pickedPersisted.isEmpty()) {
            picked.put(FORGE_PERSISTED, pickedPersisted);
        }
        CompoundTag source = wrap("ForgeCaps", KuvaStackIO.LEGACY_DATA_VERSION, picked);
        try {
            CompoundTag card = forgeCompound(oldCard, FORGE_CARD);
            CompoundTag modules = forgeCompound(oldModules, FORGE_MODULES);
            CompoundTag persisted = null;
            if (oldLedger != null || oldGuide != null) {
                persisted = new CompoundTag();
                if (oldLedger != null) {
                    if (!(oldLedger instanceof CompoundTag)) {
                        throw new BadStructure(FORGE_PERSISTED + "." + LEDGER_ROOT + " 不是 compound");
                    }
                    persisted.put(LEDGER_ROOT, oldLedger.copy());
                }
                if (oldGuide != null) {
                    persisted.put(GUIDEBOOK_GIVEN, oldGuide.copy());
                }
            }
            ListTag legacy = new ListTag();
            harvest(card, modules, legacy, KuvaStackIO.LEGACY_DATA_VERSION, regs, who);
            LOGGER.info("{} 的玩家数据从 1.20.1 Forge 版的存档导入", who);
            return new Parts(card, modules, persisted, legacy, null, source);
        } catch (BadStructure | RuntimeException e) {
            return failed(source, who, String.valueOf(e.getMessage()));
        }
    }

    /** 写回玩家档；{@code persisted} 为 null 时不写那一项 */
    public static CompoundTag write(CompoundTag card, CompoundTag modules, @Nullable CompoundTag persisted,
                                    ListTag legacy, @Nullable CompoundTag legacyRaw) {
        CompoundTag root = new CompoundTag();
        root.putInt(DATA_VERSION, KuvaStackIO.currentDataVersion());
        root.put(CARD, card);
        root.put(MODULES, modules);
        if (persisted != null) {
            root.put(PERSISTED, persisted.copy());
        }
        if (!legacy.isEmpty()) {
            root.put(LEGACY, legacy.copy());
        }
        if (legacyRaw != null) {
            root.put(LEGACY_RAW, legacyRaw.copy());
        }
        return root;
    }

    /** 固定格子里读不出的挪进 legacy，格子写成空 */
    private static void harvest(@Nullable CompoundTag card, @Nullable CompoundTag modules, ListTag legacy, int dv,
                                HolderLookup.Provider regs, String who) {
        if (card != null) {
            for (int i = 0; i < CARD_SLOTS.length; i++) {
                harvestSlot(card, CARD_SLOTS[i], "card[" + i + "]", legacy, dv, regs, who);
            }
            if (card.contains(CONFISCATED, Tag.TAG_LIST)) {
                ListTag list = card.getList(CONFISCATED, Tag.TAG_COMPOUND);
                ListTag kept = new ListTag();
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag item = list.getCompound(i);
                    if (KuvaStackIO.load(item, regs).unreadable()) {
                        legacy.add(entry("confiscated[" + i + "]", dv, item));
                        LOGGER.error("{} 的没收物品第 {} 条读不出，挪进 {}.{}：{}", who, i, ROOT, LEGACY, item);
                    } else {
                        kept.add(item);
                    }
                }
                card.put(CONFISCATED, kept);
            }
        }
        if (modules != null) {
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                String from = i < 8 ? "modules[" + i + "]" : "ephemera";
                harvestSlot(modules, MODULE_SLOTS[i], from, legacy, dv, regs, who);
            }
        }
    }

    private static void harvestSlot(CompoundTag tree, String key, String from, ListTag legacy, int dv,
                                    HolderLookup.Provider regs, String who) {
        if (!tree.contains(key, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag item = tree.getCompound(key);
        if (KuvaStackIO.loadSingle(item, regs).unreadable()) {
            legacy.add(entry(from, dv, item));
            tree.put(key, new CompoundTag());
            LOGGER.error("{} 的 {} 读不出，挪进 {}.{}，装回所属模组后放进收件箱：{}", who, from, ROOT, LEGACY, item);
        }
    }

    /** legacy 逐条再读：读出来的进收件箱、删掉这条；还是读不出的留着 */
    private static Parts retryLegacy(Parts parts, HolderLookup.Provider regs, String who) {
        if (parts.legacy().isEmpty()) {
            return parts;
        }
        ListTag kept = new ListTag();
        ListTag delivered = new ListTag();
        ListTag legacy = parts.legacy();
        for (int i = 0; i < legacy.size(); i++) {
            CompoundTag entry = legacy.getCompound(i);
            if (!entry.contains("tag", Tag.TAG_COMPOUND)) {
                kept.add(entry);
                continue;
            }
            KuvaStackIO.Loaded r = KuvaStackIO.load(entry.getCompound("tag"), regs);
            if (r.unreadable()) {
                kept.add(entry);
                continue;
            }
            List<ItemStack> items = r.all();
            for (ItemStack item : items) {
                delivered.add(KuvaStackIO.save(item, regs));
            }
            LOGGER.info("{} 的 {} 现在读得出了，放进收件箱：{}", who, entry.getString("from"), items);
        }
        if (delivered.isEmpty() && kept.size() == legacy.size()) {
            return parts;
        }
        CompoundTag persisted = parts.persisted() != null ? parts.persisted() : new CompoundTag();
        if (!delivered.isEmpty()) {
            CompoundTag ledger = persisted.getCompound(LEDGER_ROOT);
            ListTag inbox = ledger.getList(INBOX, Tag.TAG_COMPOUND);
            inbox.addAll(delivered);
            ledger.put(INBOX, inbox);
            persisted.put(LEDGER_ROOT, ledger);
        }
        return new Parts(parts.card(), parts.modules(), persisted, kept, parts.legacyRaw(), parts.source());
    }

    private static CompoundTag entry(String from, int dv, CompoundTag item) {
        CompoundTag e = new CompoundTag();
        e.putString("from", from);
        e.putInt("dv", dv);
        e.put("tag", item.copy());
        return e;
    }

    private static CompoundTag wrap(String from, int dv, @Nullable Tag tree) {
        CompoundTag raw = new CompoundTag();
        raw.putString("from", from);
        if (dv >= 0) {
            raw.putInt("dv", dv);
        }
        if (tree != null) {
            raw.put("tag", tree.copy());
        }
        return raw;
    }

    private static Parts failed(CompoundTag source, String who, String why) {
        return new Parts(null, null, null, new ListTag(), null, source).failed(who, why);
    }

    private static @Nullable CompoundTag optionalCompound(CompoundTag root, String key) throws BadStructure {
        Tag t = root.get(key);
        if (t == null) {
            return null;
        }
        if (!(t instanceof CompoundTag c)) {
            throw new BadStructure(ROOT + "." + key + " 不是 compound");
        }
        return c.copy();
    }

    private static @Nullable CompoundTag forgeCompound(@Nullable Tag t, String key) throws BadStructure {
        if (t == null) {
            return null;
        }
        if (!(t instanceof CompoundTag c)) {
            throw new BadStructure(FORGE_CAPS + "." + key + " 不是 compound");
        }
        return c.copy();
    }

    private static void putIfPresent(CompoundTag into, String key, @Nullable Tag value) {
        if (value != null) {
            into.put(key, value.copy());
        }
    }

    private static final class BadStructure extends Exception {
        BadStructure(String message) {
            super(message, null, false, false);
        }
    }
}
