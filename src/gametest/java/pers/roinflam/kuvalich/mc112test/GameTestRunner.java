package pers.roinflam.kuvalich.mc112test;

import com.google.common.collect.Iterables;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.discovery.ASMDataTable;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 专用服带 {@code -Dkuvalich.gametest=true} 启动时：换成一个全新的超平坦测试世界，登记所有 {@link GameTestHolder} 类里的用例，
 * 按 batch 一组一组跑（同一组同时开跑，组里全部结束再开下一组），跑完写 JUnit 格式的报告并停服，进程退出码 = 失败条数。
 *
 * <p>和 1.20.1 {@code GameTestServer} 对齐的地方：登记顺序（方法先进 {@code HashSet} 再逐个登记）、分组（{@code groupingBy}
 * 按 batch 名分，每 100 条拆一组）、开跑时机（登记的下一 tick 调用例）、超时判法、场地清理范围。不一样的地方见 README。</p>
 */
public final class GameTestRunner {
    static final boolean ENABLED = Boolean.getBoolean("kuvalich.gametest");
    /** 测试台自检用例的 batch 前缀：不给过滤条件时不跑 */
    public static final String SELFTEST_PREFIX = "mc112test_";

    private static final Logger LOG = LogManager.getLogger("KuvaGameTest");
    private static final String WORLD_NAME = "kuvalich-gametest";
    // 超平坦，不带村庄；地面在 y = 4，和 1.20.1 测试世界一样结构方块那层脚下就是泥土
    private static final String FLAT_PRESET = "3;minecraft:bedrock,2*minecraft:dirt,minecraft:grass;1;";
    private static final IBlockState[] FLAT_LAYERS = {
            Blocks.BEDROCK.getDefaultState(), Blocks.DIRT.getDefaultState(),
            Blocks.DIRT.getDefaultState(), Blocks.GRASS.getDefaultState()};
    private static final int ORIGIN_Y = 4;
    private static final int TESTS_PER_ROW = 8;
    // 1.20.1 是 9 / 10 格一个场地；这里拉到 64，最大的场地（中心外 20 格）之间也隔着二十来格，掉落物和走动的怪串不过去
    private static final int PLOT_PITCH = 64;
    private static final int[] EMPTY_SIZE = {5, 4, 5};

    private static final Set<String> HOLDERS = new TreeSet<>();
    private static final List<String[]> REGISTRATION_ERRORS = new ArrayList<>();
    private static final Map<String, Consumer<WorldServer>> BEFORE = new HashMap<>();
    private static final Map<String, Consumer<WorldServer>> AFTER = new HashMap<>();
    private static final List<Batch> BATCHES = new ArrayList<>();
    private static final List<GameTestInfo> ACTIVE = new ArrayList<>();
    private static final List<GameTestInfo> ALL = new ArrayList<>();
    private static final List<String[]> BATCH_ERRORS = new ArrayList<>();

    private static MinecraftServer server;
    private static WorldServer world;
    private static int batchIndex = -1;
    private static int plotIndex;
    private static boolean started;
    private static boolean finished;
    private static long startMillis;
    private static String timestamp;

    private GameTestRunner() {
    }

    private static final class Batch {
        final String name;
        final String key;
        final List<TestFunction> functions;
        final List<GameTestInfo> infos = new ArrayList<>();

        Batch(String name, String key, List<TestFunction> functions) {
            this.name = name;
            this.key = key;
            this.functions = functions;
        }
    }

    static void collectHolders(ASMDataTable table) {
        for (ASMDataTable.ASMData data : table.getAll(GameTestHolder.class.getName())) {
            HOLDERS.add(data.getClassName());
        }
    }

    /**
     * 初始化阶段专用服已经读完 server.properties、还没读世界名和地形，这里改掉，开出来的就是新的超平坦世界。
     * 难度、默认游戏模式在这之前就读过了，开服后再设
     */
    static void prepareTestWorld() {
        MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (!(s instanceof DedicatedServer)) {
            LOG.warn("GameTest 只在专用服上跑，这次不跑");
            return;
        }
        DedicatedServer ds = (DedicatedServer) s;
        ds.setProperty("level-name", WORLD_NAME);
        ds.setProperty("level-type", "FLAT");
        ds.setProperty("generator-settings", FLAT_PRESET);
        ds.setProperty("generate-structures", false);
        deleteRecursively(new File(WORLD_NAME).toPath());
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new IllegalStateException("删不掉上一次的测试世界 " + root.toAbsolutePath(), e);
        }
    }

    static void start() {
        server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (!(server instanceof DedicatedServer)) {
            return;
        }
        world = server.getWorld(0);
        startMillis = System.currentTimeMillis();
        timestamp = Instant.now().toString();
        if (world.getWorldType() != WorldType.FLAT) {
            LOG.warn("测试世界不是超平坦（{}），场地脚下的地形和预期不同", world.getWorldType().getName());
        }
        // 测试世界不存盘：自动保存会把没有玩家看着的区块排进卸载队列，跑到一半的场地会被卸掉
        for (WorldServer w : server.worlds) {
            w.disableLevelSaving = true;
        }
        world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
        WorldInfo info = world.getWorldInfo();
        info.setCleanWeatherTime(20000000);
        info.setRainTime(20000000);
        info.setThunderTime(20000000);
        info.setRaining(false);
        info.setThundering(false);
        info.setGameType(GameType.CREATIVE);
        server.setDifficultyForAllWorlds(EnumDifficulty.NORMAL);
        // 1.20.1 的 GameTestServer 不开 PVP，玩家打玩家不掉血；专用服的 server.properties 默认开着
        server.setAllowPvp(false);

        List<TestFunction> functions = register();
        List<TestFunction> selected = select(functions);
        groupIntoBatches(selected);
        LOG.info("[GameTest] 登记 {} 条，这次跑 {} 条，{} 组；过滤：{}", functions.size(), selected.size(), BATCHES.size(),
                filters().isEmpty() ? "（无）" : String.join(",", filters()));
        MinecraftForge.EVENT_BUS.register(GameTestRunner.class);
    }

    private static List<TestFunction> register() {
        Set<Method> methods = new HashSet<>();
        ClassLoader loader = GameTestRunner.class.getClassLoader();
        for (String name : HOLDERS) {
            try {
                methods.addAll(Arrays.asList(Class.forName(name, true, loader).getDeclaredMethods()));
            } catch (Throwable t) {
                REGISTRATION_ERRORS.add(new String[]{name, "测试类加载失败：" + t, stackTrace(t)});
            }
        }
        List<TestFunction> out = new ArrayList<>();
        for (Method m : methods) {
            String where = m.getDeclaringClass().getName() + "." + m.getName();
            try {
                GameTest gt = m.getAnnotation(GameTest.class);
                if (gt != null) {
                    out.add(toFunction(m, gt));
                }
                registerBatchFunction(m, m.getAnnotation(BeforeBatch.class) == null ? null : m.getAnnotation(BeforeBatch.class).batch(), BEFORE);
                registerBatchFunction(m, m.getAnnotation(AfterBatch.class) == null ? null : m.getAnnotation(AfterBatch.class).batch(), AFTER);
            } catch (RuntimeException e) {
                REGISTRATION_ERRORS.add(new String[]{where, e.getMessage(), stackTrace(e)});
            }
        }
        return out;
    }

    private static TestFunction toFunction(Method m, GameTest gt) {
        Class<?>[] params = m.getParameterTypes();
        if (params.length != 1 || params[0] != GameTestHelper.class) {
            throw new IllegalArgumentException("用例方法的参数必须是 (GameTestHelper)");
        }
        if (gt.rotationSteps() != 0 || gt.attempts() != 1 || gt.requiredSuccesses() != 1) {
            throw new IllegalArgumentException("1.12.2 测试台不支持 rotationSteps / attempts / requiredSuccesses");
        }
        m.setAccessible(true);
        String simple = m.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT);
        boolean prefix = prefixTemplate(m);
        String testName = (prefix ? simple + "." : "") + m.getName().toLowerCase(Locale.ROOT);
        String structure = templateNamespace(m, gt) + ":"
                + (gt.template().isEmpty() ? testName : (prefix ? simple + "." : "") + gt.template());
        return new TestFunction(gt.batch(), testName, structure, gt.timeoutTicks(), gt.setupTicks(), gt.required(), m);
    }

    private static boolean prefixTemplate(Method m) {
        PrefixGameTestTemplate p = m.getAnnotation(PrefixGameTestTemplate.class);
        if (p == null) {
            p = m.getDeclaringClass().getAnnotation(PrefixGameTestTemplate.class);
        }
        return p == null || p.value();
    }

    private static String templateNamespace(Method m, GameTest gt) {
        if (!gt.templateNamespace().isEmpty()) {
            return gt.templateNamespace();
        }
        GameTestHolder holder = m.getDeclaringClass().getAnnotation(GameTestHolder.class);
        return holder != null ? holder.value() : "minecraft";
    }

    private static void registerBatchFunction(Method m, String batch, Map<String, Consumer<WorldServer>> into) {
        if (batch == null) {
            return;
        }
        Class<?>[] params = m.getParameterTypes();
        if (!Modifier.isStatic(m.getModifiers()) || params.length != 1 || params[0] != WorldServer.class) {
            throw new IllegalArgumentException("batch 前后的方法必须是 static void xxx(WorldServer)");
        }
        m.setAccessible(true);
        Consumer<WorldServer> c = w -> {
            try {
                m.invoke(null, w);
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException) {
                    throw (RuntimeException) e.getCause();
                }
                throw new RuntimeException(e.getCause());
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        };
        if (into.putIfAbsent(batch, c) != null) {
            throw new IllegalArgumentException("batch '" + batch + "' 有不止一个同类的前后方法");
        }
    }

    private static List<String> filters() {
        String raw = System.getProperty("kuvalich.gametest.filter", "").trim();
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            if (!s.trim().isEmpty()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private static List<TestFunction> select(List<TestFunction> all) {
        List<String> filters = filters();
        List<TestFunction> out = new ArrayList<>();
        for (TestFunction f : all) {
            boolean keep;
            if (filters.isEmpty()) {
                keep = !f.getBatchName().startsWith(SELFTEST_PREFIX);
            } else {
                keep = false;
                for (String p : filters) {
                    if (f.getBatchName().startsWith(p) || f.getTestName().startsWith(p.toLowerCase(Locale.ROOT))) {
                        keep = true;
                        break;
                    }
                }
            }
            if (keep) {
                out.add(f);
            }
        }
        return out;
    }

    private static void groupIntoBatches(Collection<TestFunction> functions) {
        Map<String, List<TestFunction>> byName = functions.stream().collect(Collectors.groupingBy(TestFunction::getBatchName));
        for (Map.Entry<String, List<TestFunction>> e : byName.entrySet()) {
            int n = 0;
            for (List<TestFunction> part : Iterables.partition(e.getValue(), 100)) {
                BATCHES.add(new Batch(e.getKey() + ":" + (++n), e.getKey(), new ArrayList<>(part)));
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            MockPlayers.preTick();
            return;
        }
        MockPlayers.postTick();
        // 没有真玩家时世界过 300 tick 就不再更新实体；1.20.1 的测试场地是强制加载的，一直在更新
        for (WorldServer w : server.worlds) {
            w.resetUpdateEntityTick();
        }
        if (finished) {
            return;
        }
        if (!started) {
            started = true;
            runBatch(0);
            return;
        }
        for (GameTestInfo t : new ArrayList<>(ACTIVE)) {
            if (t.tick()) {
                ACTIVE.remove(t);
                report(t);
                if (batchIndex >= 0 && batchIndex < BATCHES.size() && allDone(BATCHES.get(batchIndex))) {
                    Batch b = BATCHES.get(batchIndex);
                    runBatchFunction(AFTER.get(b.key), b, "AfterBatch");
                    runBatch(batchIndex + 1);
                }
            }
        }
        if (world.getTotalWorldTime() % 200L == 0L && !finished) {
            LOG.info("[GameTest] 进度 {}/{}，当前组 {}", doneCount(), totalCount(),
                    batchIndex < BATCHES.size() ? BATCHES.get(batchIndex).name : "-");
        }
    }

    private static boolean allDone(Batch b) {
        for (GameTestInfo t : b.infos) {
            if (!t.isDone()) {
                return false;
            }
        }
        return true;
    }

    private static void runBatch(int index) {
        batchIndex = index;
        if (index >= BATCHES.size()) {
            finish();
            return;
        }
        Batch b = BATCHES.get(index);
        List<BlockPos> origins = new ArrayList<>();
        for (TestFunction f : b.functions) {
            BlockPos origin = nextPlot();
            origins.add(origin);
            spawnStructure(origin, EMPTY_SIZE);
        }
        LOG.info("[GameTest] 开跑第 {}/{} 组 '{}'（{} 条）", index + 1, BATCHES.size(), b.name, b.functions.size());
        runBatchFunction(BEFORE.get(b.key), b, "BeforeBatch");
        for (int i = 0; i < b.functions.size(); i++) {
            TestFunction f = b.functions.get(i);
            GameTestInfo info = new GameTestInfo(f, world, origins.get(i), EMPTY_SIZE);
            b.infos.add(info);
            ALL.add(info);
            info.startExecution();
            spawnStructure(origins.get(i), EMPTY_SIZE);
            String path = f.getStructureName().substring(f.getStructureName().indexOf(':') + 1);
            if (!"empty".equals(path)) {
                info.fail(new IllegalArgumentException("1.12.2 测试台只有空模板 empty，没有 " + f.getStructureName()));
                report(info);
                continue;
            }
            ACTIVE.add(info);
        }
        if (allDone(b)) {
            runBatchFunction(AFTER.get(b.key), b, "AfterBatch");
            runBatch(index + 1);
        }
    }

    private static void runBatchFunction(Consumer<WorldServer> fn, Batch b, String what) {
        if (fn == null) {
            return;
        }
        try {
            fn.accept(world);
        } catch (Throwable t) {
            LOG.error("[GameTest] 组 '{}' 的 {} 抛了异常", b.name, what, t);
            BATCH_ERRORS.add(new String[]{b.name + "." + what, String.valueOf(t), stackTrace(t)});
        }
    }

    private static BlockPos nextPlot() {
        int i = plotIndex++;
        return new BlockPos((i % TESTS_PER_ROW) * PLOT_PITCH, ORIGIN_Y, (i / TESTS_PER_ROW) * PLOT_PITCH);
    }

    /** 照 1.20.1 {@code StructureUtils#spawnStructure}：清场（范围、地层规则相同）、去掉非玩家实体、放结构方块 */
    private static void spawnStructure(BlockPos origin, int[] size) {
        for (int cx = (origin.getX() - 48) >> 4; cx <= (origin.getX() + 64) >> 4; cx++) {
            for (int cz = (origin.getZ() - 48) >> 4; cz <= (origin.getZ() + 64) >> 4; cz++) {
                world.getChunkProvider().provideChunk(cx, cz);
            }
        }
        int minX = origin.getX() - 2;
        int minY = origin.getY() - 3;
        int minZ = origin.getZ() - 3;
        int maxX = origin.getX() + size[0] - 1 + 3;
        int maxY = origin.getY() + size[1] - 1 + 20;
        int maxZ = origin.getZ() + size[2] - 1 + 3;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    IBlockState state = Blocks.AIR.getDefaultState();
                    if (y < origin.getY() && y > 0 && y <= FLAT_LAYERS.length) {
                        state = FLAT_LAYERS[y - 1];
                    }
                    p.setPos(x, y, z);
                    if (world.getBlockState(p) != state) {
                        world.setBlockState(p, state, 2);
                    }
                }
            }
        }
        world.getPendingBlockUpdates(new StructureBoundingBox(minX, minY, minZ, maxX, maxY, maxZ), true);
        for (Entity e : world.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(minX, minY, minZ, maxX, maxY, maxZ),
                e -> !(e instanceof EntityPlayer))) {
            e.setDead();
        }
        world.setBlockState(origin, Blocks.STRUCTURE_BLOCK.getDefaultState(), 3);
    }

    private static void report(GameTestInfo t) {
        if (t.hasFailed()) {
            LOG.error("[GameTest] {}{} 失败：{}", t.isRequired() ? "" : "（可选）", t.getTestName(), describe(t.getError()));
        } else {
            LOG.info("[GameTest] {} 通过（{} ms）", t.getTestName(), t.getRunTimeMillis());
        }
    }

    private static long doneCount() {
        return ALL.stream().filter(GameTestInfo::isDone).count();
    }

    private static int totalCount() {
        int n = 0;
        for (Batch b : BATCHES) {
            n += b.functions.size();
        }
        return n;
    }

    private static void finish() {
        if (finished) {
            return;
        }
        finished = true;
        int failed = writeReport();
        LOG.info("[GameTest] ========= {} 条跑完，{} 条必过的失败 =========", totalCount(), failed);
        server.initiateShutdown();
    }

    static void stopped() {
        if (server == null || !(server instanceof DedicatedServer)) {
            return;
        }
        int failed;
        if (!finished) {
            finished = true;
            LOG.error("[GameTest] 服务端在用例全部结束前停了，没跑完的记成错误");
            failed = writeReport();
        } else {
            failed = lastFailed;
        }
        // 退出码只有低 8 位靠得住，超过 250 条就报 250，确切数看报告
        FMLCommonHandler.instance().exitJava(Math.min(250, failed), false);
    }

    private static int lastFailed;

    /** 写报告，返回计入退出码的条数：必过的失败、没跑完的、登记和组前后方法出的错 */
    private static int writeReport() {
        int failures = 0;
        int errors = 0;
        int skipped = 0;
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element suites = doc.createElement("testsuites");
            doc.appendChild(suites);
            Element suite = doc.createElement("testsuite");
            suites.appendChild(suite);
            suite.setAttribute("name", "kuvalich-gametest");
            suite.setAttribute("timestamp", timestamp);
            for (String[] e : REGISTRATION_ERRORS) {
                errors++;
                Element c = testcase(doc, suite, e[0], "registration", "", 0L);
                problem(doc, c, "error", e[1], e[2]);
            }
            for (String[] e : BATCH_ERRORS) {
                errors++;
                Element c = testcase(doc, suite, e[0], "batch", "", 0L);
                problem(doc, c, "error", e[1], e[2]);
            }
            if (totalCount() == 0) {
                errors++;
                Element c = testcase(doc, suite, "no-tests-selected", "runner", "", 0L);
                problem(doc, c, "error", "没有选中任何用例（过滤条件：" + String.join(",", filters()) + "）", "");
            }
            for (Batch b : BATCHES) {
                for (int i = 0; i < b.functions.size(); i++) {
                    TestFunction f = b.functions.get(i);
                    GameTestInfo t = i < b.infos.size() ? b.infos.get(i) : null;
                    Element c = testcase(doc, suite, f.getTestName(), f.getMethod().getDeclaringClass().getName(), b.name,
                            t == null ? 0L : t.getRunTimeMillis());
                    if (t == null || !t.isDone()) {
                        errors++;
                        problem(doc, c, "error", t == null ? "没开跑" : "没跑完（第 " + t.getTick() + " tick）", "");
                    } else if (t.hasFailed()) {
                        Throwable err = t.getError();
                        if (t.isRequired()) {
                            failures++;
                            problem(doc, c, "failure", describe(err), stackTrace(err));
                        } else {
                            skipped++;
                            problem(doc, c, "skipped", describe(err), "");
                        }
                    }
                }
            }
            suite.setAttribute("tests", String.valueOf(suite.getElementsByTagName("testcase").getLength()));
            suite.setAttribute("failures", String.valueOf(failures));
            suite.setAttribute("errors", String.valueOf(errors));
            suite.setAttribute("skipped", String.valueOf(skipped));
            suite.setAttribute("time", String.valueOf((System.currentTimeMillis() - startMillis) / 1000.0D));
            File out = new File(System.getProperty("kuvalich.gametest.report", "gametest-report.xml"));
            Transformer tf = TransformerFactory.newInstance().newTransformer();
            tf.setOutputProperty(OutputKeys.INDENT, "yes");
            tf.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            tf.transform(new DOMSource(doc), new StreamResult(out));
            LOG.info("[GameTest] 报告写到 {}：失败 {}，错误 {}，可选失败 {}", out.getAbsolutePath(), failures, errors, skipped);
        } catch (Exception e) {
            LOG.error("[GameTest] 写报告失败", e);
            errors++;
        }
        lastFailed = failures + errors;
        return lastFailed;
    }

    private static Element testcase(Document doc, Element suite, String name, String classname, String batch, long millis) {
        Element c = doc.createElement("testcase");
        c.setAttribute("name", name);
        c.setAttribute("classname", classname);
        if (!batch.isEmpty()) {
            c.setAttribute("batch", batch);
        }
        c.setAttribute("time", String.valueOf(millis / 1000.0D));
        suite.appendChild(c);
        return c;
    }

    private static void problem(Document doc, Element testcase, String tag, String message, String detail) {
        Element e = doc.createElement(tag);
        e.setAttribute("message", message == null ? "" : message);
        if (detail != null && !detail.isEmpty()) {
            e.setTextContent(detail);
        }
        testcase.appendChild(e);
    }

    private static String describe(Throwable t) {
        if (t == null) {
            return "";
        }
        String msg = t instanceof GameTestAssertException || t instanceof GameTestInfo.TimeoutException
                ? t.getMessage() : t.toString();
        return t.getCause() == null ? msg : msg + " cause: " + t.getCause();
    }

    private static String stackTrace(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString().replace(System.lineSeparator(), "\n");
    }
}
