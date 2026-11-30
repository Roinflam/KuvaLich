package pers.roinflam.kuvalich.client.tooltip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderTooltipEvent;
import pers.roinflam.kuvalich.config.TooltipConfig;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.gui.TooltipComponent;
import pers.roinflam.kuvalich.mc112.gui.Window;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;
import pers.roinflam.kuvalich.mc112.text.FormattedText;
import pers.roinflam.kuvalich.mc112.util.Either;
import pers.roinflam.kuvalich.platform.ClientPlatform;
import pers.roinflam.kuvalich.platform.Services;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 1.12.2 的物品提示框只认字符串行。有人在 GatherComponents 里往提示框加了东西（武器面板、指南查阅的进度圈），
 * 这个提示框就整块自己画：取消原版的，照 1.20.1 的排法和画法重画一遍，行里的 RGB 色照原样画，
 * 原版那四个提示框事件照常发给别的模组。没人加东西的提示框一行不动，RGB 色照旧就近落 16 色。
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class TooltipTakeover {

    private static final int TOOLTIP_Z = 400;
    private static final int ROW_HEIGHT = 10;
    // 占位行行首的记号：只有格式码，原版不画、不占宽
    private static final String PLACEHOLDER_HEAD = "§r§k§r§r";
    private static final String PLACEHOLDER_BODY = "§r§k§k§r";
    private static final ClientPlatform.TooltipColors VANILLA_COLORS =
            new ClientPlatform.TooltipColors(0xF0100010, 0x505000FF, 0x5028007F);

    private static final Map<Class<?>, Function<Object, ? extends ClientTooltipComponent>> FACTORIES = new HashMap<>();

    @Nullable
    private static ItemStack capturedStack;
    @Nullable
    private static List<Component> capturedLines;
    // 自己发的那次 Pre 也会转回自带总线，别再接一次
    private static boolean firing;
    @Nullable
    private static ItemStack placeholderStack;
    @Nullable
    private static List<ClientTooltipComponent> placeholderRows;

    // 自带总线上的 GatherComponents 由这里发；登记组件工厂在启动时调，早于总线核对谁在发什么
    static {
        KuvaBus.provide(RenderTooltipEvent.GatherComponents.class);
    }

    private TooltipTakeover() {
    }

    @SuppressWarnings("unchecked")
    public static <T extends TooltipComponent> void register(Class<T> type,
                                                             Function<? super T, ? extends ClientTooltipComponent> factory) {
        FACTORIES.put(type, o -> factory.apply((T) o));
    }

    @Nullable
    static ClientTooltipComponent create(TooltipComponent data) {
        Function<Object, ? extends ClientTooltipComponent> factory = FACTORIES.get(data.getClass());
        return factory == null ? null : factory.apply(data);
    }

    /**
     * 记下物品提示行的组件原样。Forge 那边存的是带 § 码的字符串，RGB 色已经落成 16 色了，
     * 自己画的时候要拿回原来的组件。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void onItemTooltip(ItemTooltipEvent event) {
        capturedStack = event.getItemStack();
        capturedLines = new ArrayList<>(event.getToolTip());
    }

    /**
     * 放在最后：别的模组要取消原版提示框就先取消，这里不再接。
     * 行用上面记下的那份；Pre 里比记下的多出来的（JEI 这类拿到行以后自己追加的）接在后面照原样画。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 2)
    public static void onTooltipPre(RenderTooltipEvent.Pre event) {
        if (firing) {
            return;
        }
        ItemStack stack = event.getItemStack();
        List<Component> lines = capturedLines;
        if (stack == null || stack.isEmpty() || lines == null || capturedStack != stack) {
            return;
        }
        capturedStack = null;
        capturedLines = null;

        List<String> eventLines = event.getLines();
        List<Either<FormattedText, TooltipComponent>> elements = new ArrayList<>(eventLines.size() + 4);
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            // 别的模组加的行读出来就是一串带 § 码的字，照原版补上行首的颜色；本模组写进去的组件原样用
            boolean plain = line.equals(Component.literal(line.getString()));
            elements.add(Either.left(plain ? Component.literal(legacyPrefix(stack, i) + line.getString()) : line));
        }
        for (int i = lines.size(); i < eventLines.size(); i++) {
            elements.add(Either.left(Component.literal(eventLines.get(i))));
        }
        List<Either<FormattedText, TooltipComponent>> before = new ArrayList<>(elements);
        Gather gather = KuvaBus.post(new Gather(stack, elements));
        if (gather.isCanceled()) {
            event.setCanceled(true);
            return;
        }
        if (elements.equals(before)) {
            return;
        }
        if (TooltipConfig.PANEL.placeholderRows.get() && placeholders(stack, elements, event)) {
            return;
        }
        event.setCanceled(true);
        render(stack, elements, event.getX(), event.getY(), Window.get().getGuiScaledWidth(),
                Window.get().getGuiScaledHeight());
    }

    /**
     * 占位行画法：组件换成若干行空白留出位置（宽用空格凑，高按 10 像素一行取整），原版照常画提示框，
     * 字画完以后在 {@link #onTooltipPostText} 里把组件补画到占位行上。行表改不了就返回 false，退回整块自己画。
     */
    private static boolean placeholders(ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements,
                                        RenderTooltipEvent.Pre event) {
        List<String> editable = event.getEditableLines();
        if (editable == null) {
            return false;
        }
        Font font = tooltipFont(stack);
        List<String> rows = new ArrayList<>(elements.size() + 8);
        List<ClientTooltipComponent> pending = new ArrayList<>(2);
        for (Either<FormattedText, TooltipComponent> e : elements) {
            if (e.left().isPresent()) {
                FormattedText t = e.left().get();
                rows.add(t instanceof Component ? ((Component) t).toVanilla().getFormattedText() : t.getString());
                continue;
            }
            ClientTooltipComponent c = create(e.right().get());
            if (c == null) {
                continue;
            }
            pending.add(c);
            int count = Math.max(1, (c.getHeight() + ROW_HEIGHT - 1) / ROW_HEIGHT);
            rows.add(PLACEHOLDER_HEAD + padding(c.getWidth(font)));
            for (int i = 1; i < count; i++) {
                rows.add(PLACEHOLDER_BODY);
            }
        }
        List<String> original = new ArrayList<>(editable);
        try {
            editable.clear();
            editable.addAll(rows);
        } catch (UnsupportedOperationException ex) {
            // 别的模组传了只读的行表；万一清掉了一半，放回原样
            try {
                if (!editable.equals(original)) {
                    editable.clear();
                    editable.addAll(original);
                }
            } catch (UnsupportedOperationException ignored) {
            }
            return false;
        }
        placeholderStack = stack;
        placeholderRows = pending;
        return true;
    }

    // 空格 4 像素、粗体空格 5 像素，4a + 5b 能凑出 12 以上的任何宽度
    private static String padding(int width) {
        int bold = 0;
        while (bold <= 3 && (width - bold * 5) % 4 != 0) {
            bold++;
        }
        int plain = Math.max(0, (width - bold * 5 + 3) / 4);
        StringBuilder sb = new StringBuilder(plain + bold + 4);
        for (int i = 0; i < plain; i++) {
            sb.append(' ');
        }
        if (bold > 0) {
            sb.append(TextFormatting.BOLD);
            for (int i = 0; i < bold; i++) {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    @SubscribeEvent
    public static void onTooltipPostText(RenderTooltipEvent.PostText event) {
        List<ClientTooltipComponent> pending = placeholderRows;
        if (pending == null || placeholderStack != event.getItemStack()) {
            return;
        }
        placeholderStack = null;
        placeholderRows = null;
        Font font = tooltipFont(event.getItemStack());
        GuiGraphics graphics = new GuiGraphics(Minecraft.getMinecraft());
        PoseStack pose = graphics.pose();
        GlStateSnapshot own = GlPresets.spec().lighting(false).depthTest(true).depthMask(true).enter();
        pose.pushPose();
        try {
            pose.translate(0.0F, 0.0F, (float) TOOLTIP_Z);
            List<String> lines = event.getLines();
            int x = event.getX();
            int y = event.getY();
            int next = 0;
            for (int i = 0; i < lines.size() && next < pending.size(); i++) {
                if (lines.get(i).startsWith(PLACEHOLDER_HEAD)) {
                    ClientTooltipComponent c = pending.get(next++);
                    c.renderText(font, x, y, pose.last().pose(), graphics.bufferSource());
                    c.renderImage(font, x, y, graphics);
                }
                y += ROW_HEIGHT + (i == 0 ? 2 : 0);
            }
            graphics.flush();
        } finally {
            pose.popPose();
            own.restore();
        }
    }

    // 同原版 GuiScreen#getItemToolTip：第一行按稀有度上色，其余灰色
    private static String legacyPrefix(ItemStack stack, int index) {
        return index == 0 ? stack.getItem().getForgeRarity(stack).getColor().toString() : TextFormatting.GRAY.toString();
    }

    private static void render(ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements,
                               int mouseX, int mouseY, int screenW, int screenH) {
        Font font = tooltipFont(stack);
        List<ClientTooltipComponent> components = gather(elements, font, mouseX, screenW);
        if (components.isEmpty()) {
            return;
        }
        List<String> legacy = legacyLines(elements);
        ClientPlatform client = Services.client();
        ClientPlatform.TooltipPlacement placement;
        firing = true;
        try {
            placement = client.fireTooltipPre(stack, legacy, mouseX, mouseY, screenW, screenH, -1, font);
        } finally {
            firing = false;
        }
        if (placement == null) {
            return;
        }
        Font drawFont = placement.font();

        int width = 0;
        int height = components.size() == 1 ? -2 : 0;
        for (ClientTooltipComponent c : components) {
            width = Math.max(width, c.getWidth(drawFont));
            height += c.getHeight();
        }
        // 1.20.1 DefaultTooltipPositioner；屏幕尺寸取界面的，不取事件改过的（1.20.1 同样）
        int x = placement.x() + 12;
        int y = placement.y() - 12;
        if (x + width > screenW) {
            x = Math.max(x - 24 - width, 4);
        }
        if (y + height + 3 > screenH) {
            y = screenH - height - 3;
        }

        GuiGraphics graphics = new GuiGraphics(Minecraft.getMinecraft());
        PoseStack pose = graphics.pose();
        ClientPlatform.TooltipColors colors = client.fireTooltipColor(stack, legacy, x, y, drawFont, VANILLA_COLORS);
        // 1.20.1 画提示框时深度测试开着：面板的分组底带往回挪了 1 格 z，靠深度测试决定压不压得住，这里照开
        GlStateSnapshot own = GlPresets.spec().lighting(false).depthTest(true).depthMask(true).enter();
        try {
            renderBackground(graphics, x, y, width, height, colors);
            graphics.flush();
        } finally {
            own.restore();
        }
        int fx = x;
        int fy = y;
        int fw = width;
        int fh = height;
        firePost(() -> client.fireTooltipPostBackground(stack, legacy, fx, fy, drawFont, fw, fh));

        own = GlPresets.spec().lighting(false).depthTest(true).depthMask(true).enter();
        pose.pushPose();
        try {
            pose.translate(0.0F, 0.0F, (float) TOOLTIP_Z);
            Matrix4f matrix = pose.last().pose();
            MultiBufferSource.BufferSource buffers = graphics.bufferSource();
            int lineY = y;
            for (int i = 0; i < components.size(); i++) {
                ClientTooltipComponent c = components.get(i);
                c.renderText(drawFont, x, lineY, matrix, buffers);
                lineY += c.getHeight() + (i == 0 ? 2 : 0);
            }
            lineY = y;
            for (int i = 0; i < components.size(); i++) {
                ClientTooltipComponent c = components.get(i);
                c.renderImage(drawFont, x, lineY, graphics);
                lineY += c.getHeight() + (i == 0 ? 2 : 0);
            }
            graphics.flush();
        } finally {
            pose.popPose();
            own.restore();
        }
        firePost(() -> client.fireTooltipPostText(stack, legacy, fx, fy, drawFont, fw, fh));
    }

    // 别的模组在这两个事件里是照 GuiUtils 当时的状态画的：关光照、关深度测试
    private static void firePost(Runnable post) {
        GlStateSnapshot state = GlPresets.spec().lighting(false).depthTest(false).enter();
        try {
            post.run();
        } finally {
            state.restore();
        }
    }

    /** 1.20.1 {@code TooltipRenderUtil.renderTooltipBackground}；1.12.2 的配色事件只有一个底色，上下同色。 */
    private static void renderBackground(GuiGraphics g, int x, int y, int width, int height,
                                         ClientPlatform.TooltipColors colors) {
        int bg = colors.background();
        int top = colors.borderStart();
        int bottom = colors.borderEnd();
        int left = x - 3;
        int upper = y - 3;
        int w = width + 6;
        int h = height + 6;
        int z = TOOLTIP_Z;
        g.fillGradient(left, upper - 1, left + w, upper, z, bg, bg);
        g.fillGradient(left, upper + h, left + w, upper + h + 1, z, bg, bg);
        g.fillGradient(left, upper, left + w, upper + h, z, bg, bg);
        g.fillGradient(left - 1, upper, left, upper + h, z, bg, bg);
        g.fillGradient(left + w, upper, left + w + 1, upper + h, z, bg, bg);
        g.fillGradient(left, upper + 1, left + 1, upper + h - 1, z, top, bottom);
        g.fillGradient(left + w - 1, upper + 1, left + w, upper + h - 1, z, top, bottom);
        g.fillGradient(left, upper, left + w, upper + 1, z, top, top);
        g.fillGradient(left, upper + h - 1, left + w, upper + h, z, bottom, bottom);
    }

    private static Font tooltipFont(ItemStack stack) {
        FontRenderer own = stack.getItem().getFontRenderer(stack);
        return own == null ? Font.get() : Font.of(own);
    }

    /** 1.20.1 Forge {@code ForgeHooksClient.gatherTooltipComponentsFromElements} 发完事件之后那段：量宽、按需折行。 */
    static List<ClientTooltipComponent> gather(List<Either<FormattedText, TooltipComponent>> elements, Font font,
                                               int mouseX, int screenWidth) {
        int textWidth = 0;
        for (Either<FormattedText, TooltipComponent> e : elements) {
            textWidth = Math.max(textWidth, e.map(font::width, c -> 0));
        }
        boolean needsWrap = false;
        int tooltipX = mouseX + 12;
        if (tooltipX + textWidth + 4 > screenWidth) {
            tooltipX = mouseX - 16 - textWidth;
            if (tooltipX < 4) {
                if (mouseX > screenWidth / 2) {
                    textWidth = mouseX - 12 - 8;
                } else {
                    textWidth = screenWidth - 16 - mouseX;
                }
                needsWrap = true;
            }
        }
        List<ClientTooltipComponent> out = new ArrayList<>(elements.size());
        for (Either<FormattedText, TooltipComponent> e : elements) {
            if (e.right().isPresent()) {
                ClientTooltipComponent c = create(e.right().get());
                if (c != null) {
                    out.add(c);
                }
                continue;
            }
            FormattedText text = e.left().get();
            if (needsWrap && !(text instanceof Component && ((Component) text).getString().isEmpty())) {
                for (FormattedCharSequence part : font.split(text, textWidth)) {
                    out.add(new TextLine(part));
                }
            } else {
                out.add(new TextLine(text instanceof Component ? ((Component) text).getVisualOrderText()
                        : Component.literal(text.getString()).getVisualOrderText()));
            }
        }
        return out;
    }

    // 发给别的模组看的行：文字行转成带 § 码的字符串，面板这类块不进去
    private static List<String> legacyLines(List<Either<FormattedText, TooltipComponent>> elements) {
        List<String> out = new ArrayList<>(elements.size());
        for (Either<FormattedText, TooltipComponent> e : elements) {
            e.ifLeft(t -> out.add(t instanceof Component ? ((Component) t).toVanilla().getFormattedText() : t.getString()));
        }
        return out;
    }

    /** 1.20.1 {@code ClientTextTooltip}。 */
    private static final class TextLine implements ClientTooltipComponent {
        private final FormattedCharSequence text;

        TextLine(FormattedCharSequence text) {
            this.text = text;
        }

        @Override
        public int getHeight() {
            return 10;
        }

        @Override
        public int getWidth(Font font) {
            return font.width(text);
        }

        @Override
        public void renderText(Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffer) {
            font.drawInBatch(text, (float) x, (float) y, -1, true, matrix, buffer, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        }
    }

    /** 自带总线上的 GatherComponents：1.12.2 没有这个 Forge 事件，自画之前由这里发。 */
    private static final class Gather extends RenderTooltipEvent.GatherComponents {
        private final ItemStack stack;
        private final List<Either<FormattedText, TooltipComponent>> elements;

        Gather(ItemStack stack, List<Either<FormattedText, TooltipComponent>> elements) {
            this.stack = stack;
            this.elements = elements;
        }

        @Override
        public ItemStack getItemStack() {
            return stack;
        }

        @Override
        public List<Either<FormattedText, TooltipComponent>> getTooltipElements() {
            return elements;
        }
    }
}
