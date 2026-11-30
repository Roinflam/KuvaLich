package pers.roinflam.kuvalich.scan;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 用 ASM 扫编译输出、生成订阅类清单（格式见 {@link ScanIndex}）。
 * <p>
 * 构建时由 Gradle 任务 {@code generateScanIndex} 调 {@link #main}；开发环境第一次读清单时也用同一份代码重扫比对，
 * 两处判定规则不会分叉。只读类级注解和方法签名，不加载类、不跑静态块。注解按描述符认，注解挪包时改这里的常量。
 * </p>
 * <p>
 * 顺带查两端都登记的订阅类的方法签名（参数、返回值）：总线登记时反射取全部声明的方法，签名里的类型都会被解析，
 * Fabric 专用服上没有客户端类，解析到就 {@code NoClassDefFoundError}。出现 {@code bus.event.client} 包下的事件
 * 或原版客户端类（{@code net.minecraft.client}、{@code com.mojang.blaze3d}）都让构建失败。
 * 父类上的方法、{@code throws}、静态块和方法体查不到，写两端订阅类时自己注意。
 * </p>
 */
public final class ScanIndexScanner {

    static final String EVENT_BUS_SUBSCRIBER = "Lpers/roinflam/kuvalich/bus/EventBusSubscriber;";
    static final String SUBSCRIBE_EVENT = "Lpers/roinflam/kuvalich/bus/SubscribeEvent;";
    static final String CLIENT_EVENT_PREFIX = "pers/roinflam/kuvalich/bus/event/client/";
    // 1.12.2：没有 blaze3d；mc112 里画图、界面、客户端钩子那几个包只在客户端有
    static final String[] CLIENT_TYPE_PREFIXES = {"net/minecraft/client/", "net/minecraftforge/client/",
            "net/minecraftforge/fml/client/", "pers/roinflam/kuvalich/mc112/gui/",
            "pers/roinflam/kuvalich/mc112/render/", "pers/roinflam/kuvalich/mc112/hook/"};

    /** 扫描结果，已按类名排序 */
    public @Desugar record Result(List<ScanIndex.Subscriber> subscribers) {
    }

    private ScanIndexScanner() {
    }

    /**
     * 扫若干个根目录下的全部 {@code .class}（同一个类在几个根里都有只算一次；不存在的根跳过）。
     *
     * @throws IllegalStateException 发现上面说的违规写法，或注解的 {@code side} 写了认不出的值
     */
    public static Result scan(Collection<Path> roots) throws IOException {
        Map<String, ScanIndex.Subscriber> subscribers = new TreeMap<>();
        List<String> errors = new ArrayList<>();
        for (Path root : roots) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(p -> p.getFileName() != null && p.getFileName().toString().endsWith(".class"))
                        .sorted(Comparator.comparing(Path::toString))
                        .collect(Compat.toList());
            }
            for (Path file : files) {
                String fileName = file.getFileName().toString();
                if (fileName.equals("module-info.class") || fileName.equals("package-info.class")) {
                    continue;
                }
                byte[] bytes;
                try (InputStream in = Files.newInputStream(file)) {
                    bytes = Compat.readAllBytes(in);
                }
                ClassInfo info = read(bytes);
                if (!info.subscriber) {
                    continue;
                }
                if (info.side == null) {
                    errors.add(info.name + "：订阅注解的 side 写了认不出的值「" + info.rawSide + "」");
                    continue;
                }
                if (info.side == SubscriberSide.BOTH) {
                    for (String bad : info.clientEventMethods) {
                        errors.add(info.name + "#" + bad + "：两端都登记的订阅类里，方法签名不许出现 bus.event.client 包下的事件，"
                                + "把订阅类改成只在客户端（side = CLIENT），或把这个方法挪进客户端订阅类");
                    }
                    for (String bad : info.clientTypeMethods) {
                        errors.add(info.name + "#" + bad + "：两端都登记的订阅类里，方法签名不许带客户端类（专用服上没有，"
                                + "登记时反射取签名就出错），把订阅类改成只在客户端，或把这个方法挪进客户端的类");
                    }
                }
                subscribers.put(info.name, new ScanIndex.Subscriber(info.side, info.name));
            }
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException("类清单生成失败：\n  " + String.join("\n  ", errors));
        }
        return new Result(Compat.listCopyOf(subscribers.values()));
    }

    /** 把扫描结果写到 {@code outDir/META-INF/kuvalich/subscribers.idx}。 */
    public static void write(Result result, Path outDir) throws IOException {
        Path dir = outDir.resolve(ScanIndex.DIR);
        Files.createDirectories(dir);
        Compat.writeString(dir.resolve(ScanIndex.SUBSCRIBERS), ScanIndex.renderSubscribers(result.subscribers()),
                StandardCharsets.UTF_8);
    }

    /** 构建时入口。参数：输出目录（调用方先清空），之后是要扫的编译输出目录（一个或多个）。 */
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            throw new IllegalArgumentException("用法：ScanIndexScanner <输出目录> <编译输出目录>...");
        }
        List<Path> roots = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            roots.add(Compat.pathOf(args[i]));
        }
        Result result = scan(roots);
        write(result, Compat.pathOf(args[0]));
        System.out.println("类清单：订阅类 " + result.subscribers().size() + " 个（其中仅客户端 "
                + result.subscribers().stream().filter(s -> s.side() == SubscriberSide.CLIENT).count() + " 个）");
    }

    // ==================== 读一个类 ====================

    private static final class ClassInfo {
        String name;
        boolean subscriber;
        /** 认出来的端；写了认不出的值时为 null */
        SubscriberSide side = SubscriberSide.BOTH;
        String rawSide;
        final List<String> clientEventMethods = new ArrayList<>();
        final List<String> clientTypeMethods = new ArrayList<>();
    }

    static ClassInfo read(byte[] bytes) {
        ClassInfo info = new ClassInfo();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                info.name = name.replace('/', '.');
            }

            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (!EVENT_BUS_SUBSCRIBER.equals(descriptor)) {
                    return null;
                }
                info.subscriber = true;
                return new AnnotationVisitor(Opcodes.ASM5) {
                    @Override
                    public void visitEnum(String name, String enumDescriptor, String value) {
                        if ("side".equals(name)) {
                            info.rawSide = value;
                            info.side = switch (value) {
                                case "BOTH" -> SubscriberSide.BOTH;
                                case "CLIENT" -> SubscriberSide.CLIENT;
                                default -> null;
                            };
                        }
                    }
                };
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                // 总线登记时反射取全部声明的方法，所以看每个方法的整个签名，不只是带监听注解的
                List<Type> types = new ArrayList<>(Compat.listOf(Type.getArgumentTypes(descriptor)));
                types.add(Type.getReturnType(descriptor));
                for (Type type : types) {
                    if (type.getSort() == Type.ARRAY) {
                        type = type.getElementType();
                    }
                    if (type.getSort() != Type.OBJECT) {
                        continue;
                    }
                    String internal = type.getInternalName();
                    if (internal.startsWith(CLIENT_EVENT_PREFIX)) {
                        info.clientEventMethods.add(name);
                        break;
                    }
                    for (String prefix : CLIENT_TYPE_PREFIXES) {
                        if (internal.startsWith(prefix)) {
                            info.clientTypeMethods.add(name + "(" + internal + ")");
                            break;
                        }
                    }
                }
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return info;
    }
}
