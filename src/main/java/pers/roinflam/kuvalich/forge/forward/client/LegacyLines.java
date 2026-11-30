package pers.roinflam.kuvalich.forge.forward.client;

import pers.roinflam.kuvalich.mc112.text.Component;

import java.util.AbstractList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 把 Forge 提示框事件里那份带 § 码的字符串行当成组件行来读写，改动直接落到原来的表上，别的模组看得见。
 * 写进去的组件按转出来的字符串记下，读回同一行时还是原来那个对象；别的模组加的行读出来是带 § 码的纯文字组件。
 */
final class LegacyLines extends AbstractList<Component> {

    private final List<String> lines;
    private final Map<String, Component> written = new HashMap<>();

    LegacyLines(List<String> lines) {
        this.lines = lines;
    }

    @Override
    public Component get(int index) {
        String line = lines.get(index);
        Component known = written.get(line);
        return known != null ? known : Component.literal(line);
    }

    @Override
    public int size() {
        return lines.size();
    }

    @Override
    public Component set(int index, Component element) {
        Component old = get(index);
        lines.set(index, toLegacy(element));
        return old;
    }

    @Override
    public void add(int index, Component element) {
        lines.add(index, toLegacy(element));
        modCount++;
    }

    @Override
    public Component remove(int index) {
        Component old = get(index);
        lines.remove(index);
        modCount++;
        return old;
    }

    private String toLegacy(Component c) {
        String s = c.toVanilla().getFormattedText();
        written.put(s, c);
        return s;
    }
}
