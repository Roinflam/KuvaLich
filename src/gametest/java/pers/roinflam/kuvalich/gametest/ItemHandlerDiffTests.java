package pers.roinflam.kuvalich.gametest;

import org.apache.logging.log4j.LogManager;
import net.minecraft.util.NonNullList;
import pers.roinflam.kuvalich.mc112test.ServerSafe;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import javax.annotation.Nonnull;
import org.apache.logging.log4j.Logger;
import pers.roinflam.kuvalich.inventory.KuvaHandlerSlot;
import pers.roinflam.kuvalich.inventory.KuvaItemHandler;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.function.IntFunction;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 自写的 KuvaItemHandler / KuvaHandlerSlot 和 Forge 的 ItemStackHandler / SlotItemHandler 并排跑同一串随机操作，
 * 每一步比：返回值、全部格子、onContentsChanged 回调的次数、格子号和回调那一刻格子里的东西，
 * 以及返回的、存进去的、回调时看到的是不是同一个对象（两边各自给见过的对象按出现顺序编号，编号序列必须一样）。
 *
 * <p>格子那两组另记 setChanged、onTake，和 onContentsChanged 排在同一个列表里比先后。</p>
 *
 * <p>每个配置跑一个固定种子加 4 个派生种子，换基准种子加 {@code -Dkuvalich.itemDiffSeed=<数>}。每个种子的全程记录写进
 * {@code <服务端目录>/kuvalich-diff/<配置>-<序号>.txt}；对不上时报种子、第几步、两边的结果和最近的操作。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ItemHandlerDiffTests {

    private static final Logger LOGGER = LogManager.getLogger();
    // 每个配置跑 SEEDS 个种子（固定种子 + 派生的几个），每个种子 STEPS_PER_SEED 步
    private static final int SEEDS = 5;
    private static final int STEPS_PER_SEED = 2_000;
    private static final int STEPS = SEEDS * STEPS_PER_SEED;
    private static final long BASE_SEED = Long.getLong("kuvalich.itemDiffSeed", 0x6b75766114L);
    private static final int RECENT = 12;

    // 1.12.2 的 Items 里没有方块物品的常量
    private static final Item STONE = Item.getItemFromBlock(Blocks.STONE);
    private static final Item BARRIER = Item.getItemFromBlock(Blocks.BARRIER);

    // STONE 出现两次，让同种物品叠堆的情况多一些
    private static final Item[] ITEMS = {STONE, STONE, Items.PAPER, Items.ENDER_PEARL, Items.DIAMOND_SWORD, BARRIER};

    private ItemHandlerDiffTests() {
    }

    // ==================== 用例 ====================

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void handlerMatchesForge(GameTestHelper h) {
        Config[] configs = {
                new Config("handler_plain", 5, false, Ctor.SIZE, false),
                new Config("handler_rules", 6, true, Ctor.SIZE, false),
                new Config("handler_list", 4, true, Ctor.LIST, false),
                new Config("handler_single", 1, false, Ctor.NO_ARG, false),
        };
        for (int i = 0; i < configs.length; i++) {
            if (!runSeeds(h, configs[i], BASE_SEED + i)) {
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void slotMatchesForge(GameTestHelper h) {
        Config[] configs = {
                new Config("slot_plain", 4, false, Ctor.SIZE, true),
                new Config("slot_rules", 6, true, Ctor.SIZE, true),
        };
        for (int i = 0; i < configs.length; i++) {
            if (!runSeeds(h, configs[i], BASE_SEED + 100 + i)) {
                return;
            }
        }
        h.succeed();
    }

    /**
     * Shift + 双击连带移走哪些格子、界面判断是不是背包格子，都看 container 是不是同一个对象。
     * 新旧两套各自和一批原版格子摆在一起，isSameInventory 两两的结果矩阵、每个格子的容器属性必须一样。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sameInventoryMatrixMatchesForge(GameTestHelper h) {
        EntityPlayer player = h.makeMockPlayer();
        InventoryPlayer inv = player.inventory;
        InventoryBasic box = new InventoryBasic("", false, 2);
        InventoryBasic box2 = new InventoryBasic("", false, 1);
        List<Slot> vanilla = Compat.listOf(new Slot(inv, 0, 0, 0), new Slot(inv, 9, 0, 0),
                new Slot(box, 0, 0, 0), new Slot(box, 1, 0, 0), new Slot(box2, 0, 0, 0));

        ItemStackHandler fa = new ItemStackHandler(2);
        ItemStackHandler fb = new ItemStackHandler(1);
        List<Slot> forge = new ArrayList<>(Compat.listOf(new RefSlot(fa, 0), new RefSlot(fa, 1),
                new RefSlot(fb, 0)));
        forge.addAll(vanilla);

        KuvaItemHandler ka = new KuvaItemHandler(2);
        KuvaItemHandler kb = new KuvaItemHandler(1);
        List<Slot> kuva = new ArrayList<>(Compat.listOf(new KuvaHandlerSlot(ka, 0, 0, 0), new KuvaHandlerSlot(ka, 1, 0, 0),
                new KuvaHandlerSlot(kb, 0, 0, 0)));
        kuva.addAll(vanilla);

        String fm = matrix(forge);
        String km = matrix(kuva);
        if (!fm.equals(km)) {
            h.fail("isSameInventory 矩阵和 Forge 不一样\nForge:\n" + fm + "新:\n" + km);
            return;
        }
        String fp = slotProps(forge);
        String kp = slotProps(kuva);
        if (!fp.equals(kp)) {
            h.fail("格子的容器属性和 Forge 不一样\nForge:\n" + fp + "新:\n" + kp);
            return;
        }

        // 容器是类级共用的：之后新造的格子（别的物品栏、别的界面）拿到的还是同一个
        IInventory shared = kuva.get(0).inventory;
        Slot later = new KuvaHandlerSlot(new KuvaItemHandler(3), 2, 0, 0);
        Slot laterForge = new RefSlot(new ItemStackHandler(3), 2);
        if (later.inventory != shared || laterForge.inventory != forge.get(0).inventory) {
            h.fail("后造的格子没拿到同一个共用容器：新 " + (later.inventory == shared)
                    + "，Forge " + (laterForge.inventory == forge.get(0).inventory));
            return;
        }
        if (later.inventory.getClass() != laterForge.inventory.getClass()) {
            h.fail("共用容器的类型不一样：Forge " + laterForge.inventory.getClass().getName()
                    + "，新 " + later.inventory.getClass().getName());
            return;
        }

        // 新旧两套各有各的静态容器，混在同一个界面里会被分成两组；只记一笔，菜单要么全换要么不换
        LOGGER.info("ItemHandlerDiffTests：Forge 格子对新格子 isSameInventory = {}（混用时双击会分成两组）",
                forge.get(0).isSameInventory(kuva.get(0)));
        LOGGER.info("ItemHandlerDiffTests：isSameInventory 矩阵一致\n{}", km);
        h.succeed();
    }

    /**
     * 叠堆判定单独比一遍：没有标签和空标签 {} 算同一种，能力数据不同不叠。能力那一项由入口注入，
     * 先确认 Forge 上已经注入了（没注入时自写那份直接抛 IllegalStateException）。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stackRuleMatchesForge(GameTestHelper h) {
        try {
            KuvaItemHandler.canItemStacksStack(new ItemStack(STONE), new ItemStack(STONE));
        } catch (IllegalStateException e) {
            h.fail("Forge 入口没给 KuvaItemHandler 注入能力比较：" + e.getMessage());
            return;
        }

        List<Spec> all = new ArrayList<>();
        all.add(Spec.EMPTY);
        for (Item item : new Item[]{STONE, Items.PAPER, Items.ENDER_PEARL, Items.DIAMOND_SWORD, BARRIER}) {
            for (int count : new int[]{0, 1, 64}) {
                for (int tag = 0; tag < Spec.TAG_KINDS; tag++) {
                    all.add(new Spec(item, count, tag));
                }
            }
        }
        int checked = 0;
        for (Spec a : all) {
            for (Spec b : all) {
                String bad = compareStackRule(a, b);
                if (bad != null) {
                    h.fail(bad);
                    return;
                }
                checked++;
            }
        }
        Random r = new Random(BASE_SEED + 200);
        for (int i = 0; i < STEPS; i++) {
            String bad = compareStackRule(spec(r), spec(r));
            if (bad != null) {
                h.fail(bad + "（种子 " + (BASE_SEED + 200) + "，第 " + i + " 对）");
                return;
            }
            checked++;
        }
        LOGGER.info("ItemHandlerDiffTests：叠堆判定 {} 对一致", checked);
        h.succeed();
    }

    // 1.20.1 的 ItemHandlerHelper.canItemStacksStack：空标签 {} 和没标签算同一种。
    // 1.12.2 的同名方法按 hasTagCompound 判，{} 和没标签不叠，所以参照照 1.20.1 的写法自己写一份
    private static boolean forgeCanStack(ItemStack a, ItemStack b) {
        if (a.isEmpty() || !a.isItemEqual(b) || hasTag(a) != hasTag(b)) {
            return false;
        }
        return (!hasTag(a) || a.getTagCompound().equals(b.getTagCompound())) && a.areCapsCompatible(b);
    }

    private static boolean hasTag(ItemStack s) {
        return !s.isEmpty() && s.getTagCompound() != null && !s.getTagCompound().hasNoTags();
    }

    private static String compareStackRule(Spec sa, Spec sb) {
        ItemStack a = sa.build();
        ItemStack b = sb.build();
        boolean forge = forgeCanStack(a, b);
        boolean kuva = KuvaItemHandler.canItemStacksStack(a, b);
        return forge == kuva ? null : "叠堆判定不一样：" + sa + " 对 " + sb + "，Forge " + forge + "，新 " + kuva;
    }

    // ==================== 并排跑 ====================

    private enum Ctor {SIZE, LIST, NO_ARG}

    private @Desugar record Config(String name, int size, boolean rules, Ctor ctor, boolean slots) {
    }

    private static boolean runSeeds(GameTestHelper h, Config c, long seed) {
        for (int k = 0; k < SEEDS; k++) {
            long s = k == 0 ? seed : seed ^ (k * 0x9E3779B97F4A7C15L);
            if (!runDiff(h, c, s, c.name() + "-" + k)) {
                return false;
            }
        }
        return true;
    }

    private static boolean runDiff(GameTestHelper h, Config c, long seed, String tag) {
        Random r = new Random(seed);
        EntityPlayer player = h.makeMockPlayer();
        Spec[] initial = new Spec[c.size()];
        for (int i = 0; i < initial.length; i++) {
            initial[i] = c.ctor() == Ctor.LIST ? spec(r) : Spec.EMPTY;
        }
        Side forge = Side.forge(c, initial, player);
        Side kuva = Side.kuva(c, initial, player);

        StringBuilder log = new StringBuilder();
        log.append("配置 ").append(c).append("\n种子 ").append(seed).append('\n');
        Deque<String> recent = new ArrayDeque<>();

        String f0 = forge.observe(null);
        String k0 = kuva.observe(null);
        log.append("初始 | ").append(f0).append('\n');
        if (!f0.equals(k0)) {
            return report(h, tag, seed, -1, "初始状态", f0, k0, recent, log);
        }

        for (int step = 0; step < STEPS_PER_SEED; step++) {
            Op op = c.slots() ? slotOp(r, forge) : handlerOp(r, forge, c);
            String fl = forge.apply(op);
            String kl = kuva.apply(op);
            String line = step + " " + op.desc() + " | " + fl;
            log.append(line).append('\n');
            recent.addLast(line);
            if (recent.size() > RECENT) {
                recent.removeFirst();
            }
            if (!fl.equals(kl)) {
                log.append("新 | ").append(kl).append('\n');
                return report(h, tag, seed, step, op.desc(), fl, kl, recent, log);
            }
        }
        log.append("一致，共 ").append(STEPS_PER_SEED).append(" 步，Forge 一侧回调 ").append(forge.callbackTotal).append(" 次\n");
        write(h.getLevel().getMinecraftServer(), tag, log);
        LOGGER.info("ItemHandlerDiffTests：{} 一致，{} 步，种子 {}，回调 {} 次", tag, STEPS_PER_SEED, seed, forge.callbackTotal);
        return true;
    }

    private static boolean report(GameTestHelper h, String tag, long seed, int step, String desc, String fl, String kl,
                                  Deque<String> recent, StringBuilder log) {
        Path file = write(h.getLevel().getMinecraftServer(), tag, log);
        StringBuilder msg = new StringBuilder();
        msg.append("和 Forge 不一致：").append(tag).append("，种子 ").append(seed).append("，第 ").append(step).append(" 步\n");
        msg.append("操作：").append(desc).append('\n');
        msg.append("Forge：").append(fl).append('\n');
        msg.append("新   ：").append(kl).append('\n');
        msg.append("最近的操作（含这一步，右边是 Forge 的结果）：\n");
        for (String s : recent) {
            msg.append("  ").append(s).append('\n');
        }
        msg.append("全程记录：").append(file);
        LOGGER.error(msg.toString());
        h.fail(msg.toString());
        return false;
    }

    private static Path write(MinecraftServer server, String name, StringBuilder log) {
        Path dir = server.getDataDirectory().toPath().resolve("kuvalich-diff");
        Path file = dir.resolve(name + ".txt");
        try {
            Files.createDirectories(dir);
            Compat.writeString(file, log, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("ItemHandlerDiffTests：写不了 {}：{}", file, e.toString());
        }
        return file;
    }

    // ==================== 随机操作 ====================

    private interface Op {
        String desc();

        Object run(Side s);
    }

    private static Op op(String desc, Function<Side, Object> body) {
        return new Op() {
            @Override
            public String desc() {
                return desc;
            }

            @Override
            public Object run(Side s) {
                return body.apply(s);
            }
        };
    }

    private static Op handlerOp(Random r, Side ref, Config c) {
        int size = ref.h.getSlots();
        int roll = r.nextInt(100);
        if (roll < 30) {
            int slot = slot(r, size);
            Spec sp = spec(r);
            boolean sim = r.nextInt(5) < 2;
            return op("insertItem(" + slot + ", " + sp + ", " + sim + ")", s -> s.h.insert(slot, s.input(sp), sim));
        }
        if (roll < 55) {
            int slot = slot(r, size);
            int n = amount(r);
            boolean sim = r.nextInt(5) < 2;
            return op("extractItem(" + slot + ", " + n + ", " + sim + ")", s -> s.h.extract(slot, n, sim));
        }
        if (roll < 66) {
            int slot = slot(r, size);
            Spec sp = r.nextInt(4) == 0 ? Spec.EMPTY : spec(r);
            return op("setStackInSlot(" + slot + ", " + sp + ")", s -> {
                s.h.set(slot, s.input(sp));
                return null;
            });
        }
        if (roll < 72) {
            int slot = slot(r, size);
            return op("getStackInSlot(" + slot + ")", s -> s.h.get(slot));
        }
        if (roll < 75) {
            int slot = slot(r, size);
            return op("getSlotLimit(" + slot + ")", s -> s.h.limit(slot));
        }
        if (roll < 78) {
            int slot = slot(r, size);
            Spec sp = spec(r);
            return op("isItemValid(" + slot + ", " + sp + ")", s -> s.h.valid(slot, s.input(sp)));
        }
        if (roll < 79) {
            return op("getSlots()", s -> s.h.getSlots());
        }
        if (roll < 90) {
            return mutateHeld(r, ref);
        }
        if (roll < 94 && c.ctor() == Ctor.LIST) {
            int i = r.nextInt(c.size());
            Spec sp = r.nextInt(4) == 0 ? Spec.EMPTY : spec(r);
            return op("构造时传入的列表.set(" + i + ", " + sp + ")", s -> s.list.set(i, s.input(sp)));
        }
        if (roll == 94) {
            int n = 1 + r.nextInt(7);
            return op("setSize(" + n + ")", s -> {
                s.h.setSize(n);
                return null;
            });
        }
        int slot = slot(r, size);
        Spec sp = spec(r);
        return op("insertItem(" + slot + ", " + sp + ", false)", s -> s.h.insert(slot, s.input(sp), false));
    }

    private static Op slotOp(Random r, Side ref) {
        int roll = r.nextInt(100);
        if (roll < 25) {
            // 直接动物品栏，换着花样把格子弄成各种状态
            int size = ref.h.getSlots();
            int slot = r.nextInt(Math.max(1, size));
            int k = r.nextInt(4);
            if (k == 0) {
                Spec sp = spec(r);
                return op("[物品栏] insertItem(" + slot + ", " + sp + ", false)", s -> s.h.insert(slot, s.input(sp), false));
            }
            if (k == 1) {
                Spec sp = r.nextInt(4) == 0 ? Spec.EMPTY : spec(r);
                return op("[物品栏] setStackInSlot(" + slot + ", " + sp + ")", s -> {
                    s.h.set(slot, s.input(sp));
                    return null;
                });
            }
            if (k == 2) {
                int n = amount(r);
                return op("[物品栏] extractItem(" + slot + ", " + n + ", false)", s -> s.h.extract(slot, n, false));
            }
            return mutateHeld(r, ref);
        }
        if (roll == 25 && r.nextInt(4) == 0) {
            int n = 1 + r.nextInt(7);
            return op("[物品栏] setSize(" + n + ")", s -> {
                s.h.setSize(n);
                return null;
            });
        }
        int i = r.nextInt(ref.slots.length);
        String at = "格子" + i + ".";
        int k = r.nextInt(15);
        switch (k) {
            case 0: {
                Spec sp = spec(r);
                return op(at + "isItemValid(" + sp + ")", s -> s.slots[i].isItemValid(s.input(sp)));
            }
            case 1:
                return op(at + "getStack()", s -> s.slots[i].getStack());
            case 2:
                return op(at + "getHasStack()", s -> s.slots[i].getHasStack());
            case 3: {
                Spec sp = r.nextInt(4) == 0 ? Spec.EMPTY : spec(r);
                return op(at + "putStack(" + sp + ")", s -> {
                    s.slots[i].putStack(s.input(sp));
                    return null;
                });
            }
            case 4: {
                Spec sp = r.nextInt(4) == 0 ? Spec.EMPTY : spec(r);
                return op(at + "putStack(" + sp + ")（原 setByPlayer）", s -> {
                    s.slots[i].putStack(s.input(sp));
                    return null;
                });
            }
            case 5:
                return op(at + "getSlotStackLimit()", s -> s.slots[i].getSlotStackLimit());
            case 6: {
                Spec sp = spec(r);
                return op(at + "getItemStackLimit(" + sp + ")", s -> s.slots[i].getItemStackLimit(s.input(sp)));
            }
            case 7:
                return op(at + "canTakeStack()", s -> s.slots[i].canTakeStack(s.player));
            case 8: {
                int n = amount(r);
                return op(at + "decrStackSize(" + n + ")", s -> s.slots[i].decrStackSize(n));
            }
            case 9: {
                Spec sp = spec(r);
                return op(at + "safeInsert(" + sp + ")", s -> safeInsert(s.slots[i], s.input(sp), Integer.MIN_VALUE));
            }
            case 10: {
                Spec sp = spec(r);
                int n = amount(r);
                return op(at + "safeInsert(" + sp + ", " + n + ")", s -> safeInsert(s.slots[i], s.input(sp), n));
            }
            case 11: {
                int n = amount(r);
                int dec = amount(r);
                return op(at + "safeTake(" + n + ", " + dec + ")", s -> safeTake(s.slots[i], n, dec, s.player));
            }
            case 12: {
                int n = amount(r);
                int dec = amount(r);
                return op(at + "tryRemove(" + n + ", " + dec + ")", s -> tryRemove(s.slots[i], n, dec, s.player));
            }
            case 13: {
                Spec a = spec(r);
                Spec b = spec(r);
                return op(at + "onSlotChange(" + a + ", " + b + ")", s -> {
                    s.slots[i].onSlotChange(s.input(a), s.input(b));
                    return null;
                });
            }
            default:
                return op(at + "getSlotIndex()", s -> s.slots[i].getSlotIndex());
        }
    }

    // 1.12.2 的 Slot 没有 safeInsert / tryRemove / safeTake（slotClick 里是内联的）。照 1.20.1 原版 Slot 的写法在这里补一份，
    // 两边的格子走同一份流程，比的是底下那几个方法的先后和回调
    private static ItemStack safeInsert(Slot slot, ItemStack stack, int increment) {
        if (increment == Integer.MIN_VALUE) {
            increment = stack.getCount();
        }
        if (!stack.isEmpty() && slot.isItemValid(stack)) {
            ItemStack current = slot.getStack();
            int i = Math.min(Math.min(increment, stack.getCount()), slot.getItemStackLimit(stack) - current.getCount());
            if (current.isEmpty()) {
                slot.putStack(stack.splitStack(i));
            } else if (current.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(current, stack)) {
                stack.shrink(i);
                current.grow(i);
                slot.putStack(current);
            }
        }
        return stack;
    }

    // 1.20.1 取空后在这里补 setByPlayer(EMPTY)；1.12.2 这一步在 decrStackSize 里，这里不再补
    private static Optional<ItemStack> tryRemove(Slot slot, int min, int max, EntityPlayer player) {
        if (!slot.canTakeStack(player)) {
            return Optional.empty();
        }
        boolean allowModification = slot.canTakeStack(player) && slot.isItemValid(slot.getStack());
        if (!allowModification && max < slot.getStack().getCount()) {
            return Optional.empty();
        }
        ItemStack taken = slot.decrStackSize(Math.min(min, max));
        return taken.isEmpty() ? Optional.empty() : Optional.of(taken);
    }

    private static ItemStack safeTake(Slot slot, int min, int max, EntityPlayer player) {
        Optional<ItemStack> taken = tryRemove(slot, min, max, player);
        taken.ifPresent(s -> slot.onTake(player, s));
        return taken.orElse(ItemStack.EMPTY);
    }

    // 外面手里还拿着的对象被改了（菜单拿到返回值后 shrink、grow 的那种），看两边是不是同样被带着变
    private static Op mutateHeld(Random r, Side ref) {
        int n = ref.ids.size();
        if (n <= 1) {
            return op("getSlots()", s -> s.h.getSlots());
        }
        int id = 1 + r.nextInt(n - 1);
        int k = r.nextInt(5);
        int count = new int[]{0, 1, 5, 16, 64, 70}[r.nextInt(6)];
        int tag = r.nextInt(Spec.TAG_KINDS);
        String what = switch (k) {
            case 0 -> "setCount(" + count + ")";
            case 1 -> "grow(1)";
            case 2 -> "shrink(1)";
            case 3 -> "标签换成 " + Spec.tagName(tag);
            default -> "split(2)";
        };
        return op("手里的 #" + id + "." + what, s -> {
            ItemStack st = s.ids.get(id);
            switch (k) {
                case 0 -> st.setCount(count);
                case 1 -> st.grow(1);
                case 2 -> st.shrink(1);
                case 3 -> Spec.applyTag(st, tag);
                default -> {
                    return st.splitStack(2);
                }
            }
            return null;
        });
    }

    private static int slot(Random r, int size) {
        if (r.nextInt(100) < 6) {
            return switch (r.nextInt(3)) {
                case 0 -> -1;
                case 1 -> size;
                default -> size + 1;
            };
        }
        return r.nextInt(Math.max(1, size));
    }

    private static int amount(Random r) {
        return switch (r.nextInt(14)) {
            case 0 -> -1;
            case 1 -> 0;
            case 2 -> 1;
            case 3 -> 2;
            case 4 -> 16;
            case 5 -> 63;
            case 6 -> 64;
            case 7 -> 65;
            case 8 -> Integer.MAX_VALUE;
            default -> 1 + r.nextInt(64);
        };
    }

    private static Spec spec(Random r) {
        if (r.nextInt(12) == 0) {
            return Spec.EMPTY;
        }
        Item item = ITEMS[r.nextInt(ITEMS.length)];
        int count = switch (r.nextInt(16)) {
            case 0 -> 0;
            case 1 -> -1;
            case 2 -> 1;
            case 3 -> 2;
            case 4 -> 63;
            case 5 -> 64;
            case 6 -> 65;
            case 7 -> 100;
            case 8, 9, 10 -> 1 + r.nextInt(16);
            default -> 1 + r.nextInt(64);
        };
        int tag = new int[]{0, 0, 0, 0, 0, 1, 2, 2, 3, 4}[r.nextInt(10)];
        return new Spec(item, count, tag);
    }

    /**
     * 一件输入物品的写法。两边各按它造一个新对象，不用 copy()：数量为 0 的物品 copy() 出来是 EMPTY 单例，
     * 两边就不是同一种对象了。
     */
    private @Desugar record Spec(Item item, int count, int tag) {
        static final Spec EMPTY = new Spec(null, 0, 0);
        static final int TAG_KINDS = 5;

        ItemStack build() {
            if (item == null) {
                return ItemStack.EMPTY;
            }
            ItemStack s = new ItemStack(item, count);
            applyTag(s, tag);
            return s;
        }

        // 0 没有标签，1 空标签 {}（Forge 叠堆判定当成没有标签，原版 isSameItemSameTags 不当），其余是几种不同内容
        static void applyTag(ItemStack s, int kind) {
            switch (kind) {
                case 0 -> s.setTagCompound(null);
                case 1 -> s.setTagCompound(new NBTTagCompound());
                case 2 -> KuvaItemData.update(s, t -> t.setInteger("a", 1));
                case 3 -> KuvaItemData.update(s, t -> t.setInteger("a", 2));
                default -> KuvaItemData.updateSub(s, "kuvalich_modules", t -> t.setInteger("ModuleLevel", 3));
            }
        }

        static String tagName(int kind) {
            return switch (kind) {
                case 0 -> "无";
                case 1 -> "{}";
                case 2 -> "{a:1}";
                case 3 -> "{a:2}";
                default -> "{kuvalich_modules}";
            };
        }

        @Override
        public String toString() {
            if (item == null) {
                return "EMPTY";
            }
            return Item.REGISTRY.getNameForObject(item).getResourcePath() + "x" + count + (tag == 0 ? "" : tagName(tag));
        }
    }

    // ==================== 一侧 ====================

    /** 两边共用的口子，名字故意和两个类的方法错开，免得看不出调的是哪个 */
    private interface H {
        int getSlots();

        ItemStack raw(int slot);

        ItemStack get(int slot);

        void set(int slot, ItemStack stack);

        ItemStack insert(int slot, ItemStack stack, boolean simulate);

        ItemStack extract(int slot, int amount, boolean simulate);

        int limit(int slot);

        boolean valid(int slot, ItemStack stack);

        void setSize(int size);
    }

    // 回调或格子事件：事件名、格子号、那一刻格子里是哪个对象和当时的样子；onTake 另记拿走的那件
    private @Desugar record Cb(String event, int slot, ItemStack seen, String then, ItemStack extra, String extraThen) {
        static Cb of(String event, int slot, ItemStack seen, ItemStack extra) {
            return new Cb(event, slot, seen, seen == null ? "" : Ids.body(seen), extra, extra == null ? "" : Ids.body(extra));
        }
    }

    // 带规则的配置：屏障一律不收；2 号不收带标签的；纸只放进空格或已有纸的格子（会先读这一格，
    // 越界时先在这里报错，看「先问 isItemValid 再查格子号」的先后）；4 号不收别的格子里已有的同种物品（像扉的卡槽）
    private static boolean rulesValid(IntFunction<ItemStack> view, int slots, int slot, ItemStack stack) {
        if (stack.getItem() == BARRIER) {
            return false;
        }
        if (slot == 2 && KuvaItemData.hasData(stack)) {
            return false;
        }
        if (stack.getItem() == Items.PAPER) {
            ItemStack cur = view.apply(slot);
            return cur.isEmpty() || cur.getItem() == Items.PAPER;
        }
        if (slot == 4) {
            for (int j = 0; j < slots; j++) {
                if (j != slot && view.apply(j).getItem() == stack.getItem()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int rulesLimit(int slot) {
        return switch (slot) {
            case 1 -> 16;
            case 3 -> 1;
            case 5 -> 100;
            default -> 64;
        };
    }

    /**
     * 1.20.1 的 SlotItemHandler：mayPlace 只问物品栏，不做模拟放入；isSameInventory 看共用容器是不是同一个。
     * 1.12.2 的同名类在 isItemValid 里多做一次模拟放入（会多出两次 onContentsChanged 回调），
     * isSameInventory 改成按物品栏比，两处都和 KuvaHandlerSlot 要对的 1.20.1 行为不同，参照这边改回去。
     * 1.12.2 的 slotClick 取走只调 decrStackSize，KuvaHandlerSlot 在里面补了拿空后的 putStack(EMPTY)，参照同样补。
     */
    private static class RefSlot extends SlotItemHandler {
        RefSlot(IItemHandler handler, int index) {
            super(handler, index, 0, 0);
        }

        @Override
        public boolean isItemValid(@Nonnull ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }
            return getItemHandler().isItemValid(getSlotIndex(), stack);
        }

        @Override
        @Nonnull
        public ItemStack decrStackSize(int amount) {
            ItemStack taken = super.decrStackSize(amount);
            if (!taken.isEmpty() && getStack().isEmpty()) {
                putStack(ItemStack.EMPTY);
            }
            return taken;
        }

        @Override
        public boolean isSameInventory(Slot other) {
            return inventory == other.inventory;
        }
    }

    // 1.12.2 的 ItemStackHandler 和 1.20.1 的差两处：insertItem 不问 isItemValid，extractItem 模拟整格取走时返回格子里的原对象。
    // 这两个方法照 1.20.1 的写法覆写，别的都用 Forge 自己的
    private static final class ForgeH extends ItemStackHandler implements H {
        private final boolean rules;
        private final List<Cb> cb;

        ForgeH(boolean rules, List<Cb> cb) {
            super();
            this.rules = rules;
            this.cb = cb;
        }

        ForgeH(int size, boolean rules, List<Cb> cb) {
            super(size);
            this.rules = rules;
            this.cb = cb;
        }

        ForgeH(NonNullList<ItemStack> list, boolean rules, List<Cb> cb) {
            super(list);
            this.rules = rules;
            this.cb = cb;
        }

        static ForgeH of(Config c, NonNullList<ItemStack> list, List<Cb> cb) {
            return switch (c.ctor()) {
                case NO_ARG -> new ForgeH(c.rules(), cb);
                case SIZE -> new ForgeH(c.size(), c.rules(), cb);
                case LIST -> new ForgeH(list, c.rules(), cb);
            };
        }

        @Override
        protected void onContentsChanged(int slot) {
            cb.add(Cb.of("onContentsChanged", slot, stacks.get(slot), null));
        }

        @Override
        @Nonnull
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
            if (!isItemValid(slot, stack)) {
                return stack;
            }
            validateSlotIndex(slot);
            ItemStack existing = this.stacks.get(slot);
            int limit = getStackLimit(slot, stack);
            if (!existing.isEmpty()) {
                if (!forgeCanStack(stack, existing)) {
                    return stack;
                }
                limit -= existing.getCount();
            }
            if (limit <= 0) {
                return stack;
            }
            boolean reachedLimit = stack.getCount() > limit;
            if (!simulate) {
                if (existing.isEmpty()) {
                    this.stacks.set(slot, reachedLimit ? ItemHandlerHelper.copyStackWithSize(stack, limit) : stack);
                } else {
                    existing.grow(reachedLimit ? limit : stack.getCount());
                }
                onContentsChanged(slot);
            }
            return reachedLimit ? ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - limit) : ItemStack.EMPTY;
        }

        @Override
        @Nonnull
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (simulate && amount != 0) {
                validateSlotIndex(slot);
                ItemStack existing = this.stacks.get(slot);
                if (!existing.isEmpty() && existing.getCount() <= Math.min(amount, existing.getMaxStackSize())) {
                    return existing.copy();
                }
            }
            return super.extractItem(slot, amount, simulate);
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return rules ? rulesValid(this::getStackInSlot, getSlots(), slot, stack) : super.isItemValid(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return rules ? rulesLimit(slot) : super.getSlotLimit(slot);
        }

        @Override
        public ItemStack raw(int slot) {
            return stacks.get(slot);
        }

        @Override
        public ItemStack get(int slot) {
            return getStackInSlot(slot);
        }

        @Override
        public void set(int slot, ItemStack stack) {
            setStackInSlot(slot, stack);
        }

        @Override
        public ItemStack insert(int slot, ItemStack stack, boolean simulate) {
            return insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extract(int slot, int amount, boolean simulate) {
            return extractItem(slot, amount, simulate);
        }

        @Override
        public int limit(int slot) {
            return getSlotLimit(slot);
        }

        @Override
        public boolean valid(int slot, ItemStack stack) {
            return isItemValid(slot, stack);
        }
    }

    private static final class KuvaH extends KuvaItemHandler implements H {
        private final boolean rules;
        private final List<Cb> cb;

        KuvaH(boolean rules, List<Cb> cb) {
            super();
            this.rules = rules;
            this.cb = cb;
        }

        KuvaH(int size, boolean rules, List<Cb> cb) {
            super(size);
            this.rules = rules;
            this.cb = cb;
        }

        KuvaH(NonNullList<ItemStack> list, boolean rules, List<Cb> cb) {
            super(list);
            this.rules = rules;
            this.cb = cb;
        }

        static KuvaH of(Config c, NonNullList<ItemStack> list, List<Cb> cb) {
            return switch (c.ctor()) {
                case NO_ARG -> new KuvaH(c.rules(), cb);
                case SIZE -> new KuvaH(c.size(), c.rules(), cb);
                case LIST -> new KuvaH(list, c.rules(), cb);
            };
        }

        @Override
        protected void onContentsChanged(int slot) {
            cb.add(Cb.of("onContentsChanged", slot, stacks.get(slot), null));
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return rules ? rulesValid(this::getStackInSlot, getSlots(), slot, stack) : super.isItemValid(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return rules ? rulesLimit(slot) : super.getSlotLimit(slot);
        }

        @Override
        public ItemStack raw(int slot) {
            return stacks.get(slot);
        }

        @Override
        public ItemStack get(int slot) {
            return getStackInSlot(slot);
        }

        @Override
        public void set(int slot, ItemStack stack) {
            setStackInSlot(slot, stack);
        }

        @Override
        public ItemStack insert(int slot, ItemStack stack, boolean simulate) {
            return insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extract(int slot, int amount, boolean simulate) {
            return extractItem(slot, amount, simulate);
        }

        @Override
        public int limit(int slot) {
            return getSlotLimit(slot);
        }

        @Override
        public boolean valid(int slot, ItemStack stack) {
            return isItemValid(slot, stack);
        }
    }

    /**
     * 见过的对象按出现顺序编号，EMPTY 单例固定是 0。两边按同样的顺序登记，所以别名关系一样时编号也一样。
     */
    private static final class Ids {
        private final IdentityHashMap<ItemStack, Integer> map = new IdentityHashMap<>();
        private final List<ItemStack> byId = new ArrayList<>();

        Ids() {
            id(ItemStack.EMPTY);
        }

        int id(ItemStack s) {
            Integer i = map.get(s);
            if (i == null) {
                i = byId.size();
                map.put(s, i);
                byId.add(s);
            }
            return i;
        }

        int size() {
            return byId.size();
        }

        ItemStack get(int id) {
            return byId.get(id);
        }

        String show(ItemStack s) {
            if (s == null) {
                return "null";
            }
            return "#" + id(s) + " " + body(s);
        }

        static String body(ItemStack s) {
            NBTTagCompound tag = s.getTagCompound();
            String body;
            if (s == ItemStack.EMPTY) {
                body = "EMPTY单例";
            } else if (s.isEmpty()) {
                // getItem() / getCount() 对空物品一律给空气和 0，-1 个和 0 个分不出来，读原始字段
                Item raw = Raw.item(s);
                body = "空(" + (raw == null ? "null" : Item.REGISTRY.getNameForObject(raw).getResourcePath()) + "x" + Raw.count(s) + ")";
            } else {
                body = Item.REGISTRY.getNameForObject(s.getItem()).getResourcePath() + "x" + s.getCount();
            }
            return body + (tag == null ? "" : tag.toString());
        }
    }

    private static final class Raw {
        private static Field item;
        private static Field count;

        private static void resolve() {
            if (item != null) {
                return;
            }
            count = Reflect.field(ItemStack.class, "stackSize", "field_77994_a");
            item = Reflect.field(ItemStack.class, "item", "field_151002_e");
        }

        static Item item(ItemStack s) {
            resolve();
            return Reflect.get(item, s);
        }

        static int count(ItemStack s) {
            resolve();
            return Reflect.<Integer>get(count, s);
        }
    }

    private static final class Side {
        final H h;
        final Slot[] slots;
        final NonNullList<ItemStack> list;
        final EntityPlayer player;
        final Ids ids = new Ids();
        final List<Cb> cb = new ArrayList<>();
        final List<ItemStack> inputs = new ArrayList<>();
        int callbackTotal;

        private Side(boolean forge, Config c, Spec[] initial, EntityPlayer player) {
            this.player = player;
            this.list = NonNullList.withSize(initial.length, ItemStack.EMPTY);
            for (int i = 0; i < initial.length; i++) {
                ItemStack s = initial[i].build();
                ids.id(s);
                list.set(i, s);
            }
            if (forge) {
                ForgeH fh = ForgeH.of(c, list, cb);
                this.h = fh;
                this.slots = new Slot[c.slots() ? fh.getSlots() : 0];
                for (int i = 0; i < slots.length; i++) {
                    slots[i] = new RefSlot(fh, i) {
                        @Override
                        public void onSlotChanged() {
                            slotEvent("setChanged", getSlotIndex(), null);
                            super.onSlotChanged();
                        }

                        @Override
                        @Nonnull
                        public ItemStack onTake(@Nonnull EntityPlayer p, @Nonnull ItemStack stack) {
                            slotEvent("onTake", getSlotIndex(), stack);
                            return super.onTake(p, stack);
                        }
                    };
                }
            } else {
                KuvaH kh = KuvaH.of(c, list, cb);
                this.h = kh;
                this.slots = new Slot[c.slots() ? kh.getSlots() : 0];
                for (int i = 0; i < slots.length; i++) {
                    slots[i] = new KuvaHandlerSlot(kh, i, 0, 0) {
                        @Override
                        public void onSlotChanged() {
                            slotEvent("setChanged", getSlotIndex(), null);
                            super.onSlotChanged();
                        }

                        @Override
                        @Nonnull
                        public ItemStack onTake(@Nonnull EntityPlayer p, @Nonnull ItemStack stack) {
                            slotEvent("onTake", getSlotIndex(), stack);
                            return super.onTake(p, stack);
                        }
                    };
                }
            }
        }

        static Side forge(Config c, Spec[] initial, EntityPlayer player) {
            return new Side(true, c, initial, player);
        }

        static Side kuva(Config c, Spec[] initial, EntityPlayer player) {
            return new Side(false, c, initial, player);
        }

        void slotEvent(String event, int slot, ItemStack extra) {
            ItemStack seen = slot >= 0 && slot < h.getSlots() ? h.raw(slot) : null;
            cb.add(Cb.of(event, slot, seen, extra));
        }

        ItemStack input(Spec sp) {
            ItemStack s = sp.build();
            ids.id(s);
            inputs.add(s);
            return s;
        }

        String apply(Op op) {
            cb.clear();
            inputs.clear();
            Object ret;
            try {
                ret = op.run(this);
            } catch (RuntimeException e) {
                ret = e;
            }
            callbackTotal += cb.size();
            return observe(ret);
        }

        /** 返回值 → 回调 → 这一步的输入物品 → 全部格子，按这个顺序登记新对象 */
        String observe(Object ret) {
            StringBuilder sb = new StringBuilder();
            sb.append("返回 ").append(value(ret));
            sb.append(" 回调[");
            for (int i = 0; i < cb.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                Cb e = cb.get(i);
                sb.append(e.event()).append(' ').append(e.slot()).append(':');
                if (e.seen() == null) {
                    sb.append("越界");
                } else {
                    sb.append('#').append(ids.id(e.seen())).append(" 当时 ").append(e.then());
                }
                if (e.extra() != null) {
                    sb.append(" 拿走 #").append(ids.id(e.extra())).append(" 当时 ").append(e.extraThen());
                }
            }
            sb.append("] 输入[");
            for (int i = 0; i < inputs.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(ids.show(inputs.get(i)));
            }
            int n = h.getSlots();
            sb.append("] 格子(").append(n).append(")[");
            for (int i = 0; i < n; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(ids.show(h.raw(i)));
            }
            sb.append(']');
            return sb.toString();
        }

        private String value(Object ret) {
            if (ret == null) {
                return "无";
            }
            if (ret instanceof ItemStack s) {
                return ids.show(s);
            }
            if (ret instanceof Optional<?> o) {
                return o.map(v -> "Optional(" + ids.show((ItemStack) v) + ")").orElse("Optional.empty");
            }
            if (ret instanceof Throwable t) {
                return "抛出 " + t.getClass().getName() + ": " + t.getMessage();
            }
            return String.valueOf(ret);
        }
    }

    // ==================== 矩阵 ====================

    private static String matrix(List<Slot> slots) {
        StringBuilder sb = new StringBuilder();
        for (Slot a : slots) {
            for (Slot b : slots) {
                sb.append(a.isSameInventory(b) ? '1' : '0');
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private static String slotProps(List<Slot> slots) {
        StringBuilder sb = new StringBuilder();
        IInventory first = slots.get(0).inventory;
        for (Slot s : slots) {
            IInventory c = s.inventory;
            sb.append(c.getClass().getName())
                    .append(" 容量=").append(c.getSizeInventory())
                    .append(" 是背包=").append(c instanceof InventoryPlayer)
                    .append(" 同第一个=").append(c == first)
                    .append(" getContainerSlot=").append(s.getSlotIndex())
                    .append(" getSlotIndex=").append(s.slotNumber)
                    .append(" getMaxStackSize=").append(s.getSlotStackLimit())
                    .append(" isActive=").append(ServerSafe.enabled(s))
                    .append('\n');
        }
        return sb.toString();
    }
}
