package pers.roinflam.kuvalich.client.tooltip;

import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.text.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

// 排版对拍用例：同一份面板数据、同一组宽高，逐行逐格写出坐标。1.20.1 那边套同一份代码出期望值
final class LayoutCases {

    private static final String[] LABELS = {"暴击率", "Crit Chance", "伤害", "多重射击", "Fire Rate", "状态几率", "穿透",
            "Reload", "元素伤害", "Zoom", "攻速", "Punch Through", "弹匣容量", "触发几率", "i", "WWW"};
    private static final String[] VALUES = {"+12%", "x1.5", "300", "-20%", "+125.5%", "0.8s", "+3", "12/60", "+1000%",
            "1", "无"};
    private static final String[] NAMES = {"膛线", "Serration", "致命火力", "Split Chamber", "毒蛇", "Hornet Strike",
            "急速死亡", "Point Strike", "膛室", "裂罅 Prime", "Vital Sense", "地狱弹膛", "x"};
    private static final int[] WIDTHS = {90, 140, 200, 260, 320, 480};
    private static final int[] HEIGHTS = {120, 200, 300, 520};

    private long seed;

    private LayoutCases(long seed) {
        this.seed = seed;
    }

    private int next(int bound) {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (int) ((seed >>> 33) % bound);
    }

    private String pick(String[] a) {
        return a[next(a.length)];
    }

    private Component headerOrNull() {
        return next(3) == 0 ? null : Component.literal(pick(NAMES));
    }

    private PanelGridTooltip panel() {
        List<PanelGridTooltip.Section> sections = new ArrayList<>();
        int count = 1 + next(4);
        for (int s = 0; s < count; s++) {
            int kind = next(5);
            if (kind <= 1) {
                List<PanelGridTooltip.Cell> cells = new ArrayList<>();
                int n = 1 + next(30);
                for (int i = 0; i < n; i++) {
                    PanelGridTooltip.Cell c = new PanelGridTooltip.Cell(Component.literal(pick(LABELS)),
                            Component.literal(pick(VALUES)));
                    cells.add(next(6) == 0 ? c.asWide() : c);
                }
                sections.add(new PanelGridTooltip.Pairs(headerOrNull(), cells));
            } else if (kind == 2) {
                List<List<Component>> rows = new ArrayList<>();
                int n = 1 + next(6);
                for (int i = 0; i < n; i++) {
                    List<Component> row = new ArrayList<>();
                    row.add(Component.literal(pick(NAMES)));
                    row.add(Component.literal(pick(VALUES)));
                    row.add(Component.literal(pick(VALUES)));
                    rows.add(row);
                }
                PanelGridTooltip.Align[] aligns = {PanelGridTooltip.Align.LEFT,
                        next(2) == 0 ? PanelGridTooltip.Align.RIGHT : PanelGridTooltip.Align.LEFT,
                        PanelGridTooltip.Align.RIGHT};
                sections.add(new PanelGridTooltip.Table(headerOrNull(), rows, aligns));
            } else if (kind == 3) {
                List<Component> items = new ArrayList<>();
                int n = 1 + next(30);
                for (int i = 0; i < n; i++) {
                    items.add(Component.literal(pick(NAMES)));
                }
                sections.add(new PanelGridTooltip.Columns(headerOrNull(), items));
            } else {
                List<Component> lines = new ArrayList<>();
                int n = 1 + next(4);
                for (int i = 0; i < n; i++) {
                    lines.add(Component.literal(pick(LABELS) + " " + pick(VALUES) + " " + pick(NAMES)));
                }
                sections.add(new PanelGridTooltip.Flow(headerOrNull(), lines));
            }
        }
        return new PanelGridTooltip(sections, next(4));
    }

    /** 每个用例一段文字：宽高、每行的底带和每个格子的 x、对齐、文字。 */
    static List<String> run(Font font, int panels) throws ReflectiveOperationException {
        List<String> out = new ArrayList<>();
        for (int p = 0; p < panels; p++) {
            PanelGridTooltip data = new LayoutCases(p * 7919L + 17L).panel();
            for (int w : WIDTHS) {
                for (int h : HEIGHTS) {
                    ClientPanelGridTooltip t = ClientPanelGridTooltip.layout(data, font, w, h);
                    out.add(dump(t, font, "panel " + p + " w" + w + " h" + h));
                }
            }
        }
        return out;
    }

    private static String dump(ClientPanelGridTooltip t, Font font, String title) throws ReflectiveOperationException {
        StringBuilder sb = new StringBuilder(title).append(" -> ").append(t.getWidth(font)).append('x')
                .append(t.getHeight()).append('\n');
        Field linesField = ClientPanelGridTooltip.class.getDeclaredField("lines");
        linesField.setAccessible(true);
        for (Object line : (List<?>) linesField.get(t)) {
            sb.append(call(line, "band") ? "#" : " ");
            for (Object piece : (List<?>) call(line, "pieces")) {
                Component text = call(piece, "text");
                sb.append(' ').append(call(piece, "x").toString()).append(':')
                        .append(call(piece, "align").toString().charAt(0)).append(':').append(text.getString());
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static <T> T call(Object o, String name) throws ReflectiveOperationException {
        Method m = o.getClass().getDeclaredMethod(name);
        m.setAccessible(true);
        return (T) m.invoke(o);
    }
}
