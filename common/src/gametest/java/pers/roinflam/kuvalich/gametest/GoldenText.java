package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 基准文本：测试把结果一行行写进 {@code <服务端目录>/kuvalich-golden/<名字>.txt}，测试本身不和基准比，
 * 比对由验收时拿两次跑出来的文件逐字比。
 *
 * <p>测试玩家的 UUID 每次随机，写进文本前要用 {@link #alias} 换成固定代号，不然两次跑的文本永远不一样。
 * 只用原版类，这样以后两个加载器能共用。</p>
 */
public final class GoldenText {

    private final String name;
    private final StringBuilder sb = new StringBuilder();
    private final Map<String, String> aliases = new LinkedHashMap<>();

    public GoldenText(String name) {
        this.name = name;
    }

    /** 以后文本里出现这个 UUID（连字符写法和 NBT 的 [I;…] 写法）都换成 {@code tag} */
    public GoldenText alias(UUID id, String tag) {
        aliases.put(id.toString(), tag);
        aliases.put(NbtUtils.createUUID(id).toString(), tag);
        return this;
    }

    public GoldenText line(String s) {
        sb.append(s).append('\n');
        return this;
    }

    public GoldenText kv(String k, Object v) {
        return line(k + " = " + v);
    }

    public static String stack(ItemStack s) {
        if (s == null || s.isEmpty()) {
            return "-";
        }
        String id = String.valueOf(BuiltInRegistries.ITEM.getKey(s.getItem()));
        // 1.20.1 写的是物品的 tag；1.21.1 对应的是组件补丁，按存档里的写法编成 NBT
        DataComponentPatch patch = s.getComponentsPatch();
        if (patch.isEmpty()) {
            return id + " x" + s.getCount();
        }
        Tag tag = DataComponentPatch.CODEC
                .encodeStart(KuvaTestKit.registries().createSerializationContext(NbtOps.INSTANCE), patch)
                .getOrThrow();
        return id + " x" + s.getCount() + " " + tag;
    }

    public static String tag(Tag t) {
        return t == null ? "null" : t.toString();
    }

    public String text() {
        String out = sb.toString();
        for (Map.Entry<String, String> e : aliases.entrySet()) {
            out = out.replace(e.getKey(), e.getValue());
        }
        return out;
    }

    public void write(MinecraftServer server) {
        Path dir = server.getServerDirectory().resolve("kuvalich-golden");
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(name + ".txt"), text(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了基准文本 " + name, e);
        }
    }
}
