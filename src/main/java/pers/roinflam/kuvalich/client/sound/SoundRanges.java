package pers.roinflam.kuvalich.client.sound;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 1.12.2 的 sounds.json 没有衰减距离，1.20.1 里写了的那些事件挪到 {@code sound_ranges.json}（事件名 → 格数）。
 * 1.12.2 听得见的范围是 16 × max(开播时的音量, 1)，所以要远传的声音在开播那一下把音量报成 格数 / 16 倍。
 */
public final class SoundRanges {

    /** 1.12.2 写死的基础衰减距离 */
    static final float BASE_RANGE = 16.0F;

    private static Map<String, Float> ranges;

    private SoundRanges() {
    }

    /** 本模组事件的衰减距离（格）；没写的是 16 */
    static float rangeOf(String eventPath) {
        Map<String, Float> m = ranges;
        if (m == null) {
            m = load();
            ranges = m;
        }
        Float r = m.get(eventPath);
        return r == null ? BASE_RANGE : r;
    }

    public static IResourceManagerReloadListener reloadListener() {
        return manager -> ranges = null;
    }

    private static Map<String, Float> load() {
        Map<String, Float> out = new HashMap<>();
        try (IResource res = Minecraft.getMinecraft().getResourceManager()
                .getResource(KuvaIds.of(Reference.MOD_ID, "sound_ranges.json"));
             Reader reader = new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8)) {
            JsonObject obj = new JsonParser().parse(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                out.put(e.getKey(), e.getValue().getAsFloat());
            }
        } catch (Exception e) {
            LogUtil.error("读不了 sound_ranges.json，远处的声音按 16 格算", e);
        }
        return out;
    }
}
