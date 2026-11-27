package pers.roinflam.kuvalich.gametest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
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
 * 逻辑值文本，写进 {@code <服务端目录>/kuvalich-logic/<名字>.txt}，和 {@link GoldenText} 的原始金样分开放。
 * 原始金样比的是字节，换了存法（1.21.1 的物品组件）就没法比；这里写的是读出来的值，两个版本应当逐字相同。
 */
public final class LogicText {

    private final String name;
    private final StringBuilder sb = new StringBuilder();
    private final Map<String, String> aliases = new LinkedHashMap<>();

    public LogicText(String name) {
        this.name = name;
    }

    public LogicText alias(UUID id, String tag) {
        aliases.put(id.toString(), tag);
        aliases.put(NbtUtils.createUUID(id).toString(), tag);
        return this;
    }

    public LogicText line(String s) {
        sb.append(s).append('\n');
        return this;
    }

    public LogicText kv(String k, Object v) {
        return line(k + " = " + v);
    }

    public static String item(ItemStack s) {
        return LogicItems.render(s);
    }

    /** 一棵 NBT 摊平后逐行写，每行前面加 {@code prefix} */
    public LogicText tree(String prefix, CompoundTag tag) {
        LogicItems.flatten(tag).forEach((k, v) -> kv(prefix + k, v));
        return this;
    }

    public String text() {
        String out = sb.toString();
        for (Map.Entry<String, String> e : aliases.entrySet()) {
            out = out.replace(e.getKey(), e.getValue());
        }
        return out;
    }

    public static Path dir(MinecraftServer server) {
        return server.getServerDirectory().toPath().resolve("kuvalich-logic");
    }

    public void write(MinecraftServer server) {
        Path dir = dir(server);
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(name + ".txt"), text(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了逻辑值文本 " + name, e);
        }
    }
}
