package pers.roinflam.kuvalich.scan;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/** 读清单：合法的读得对，缺文件、空清单、首行不对、行格式不对、没排序都抛异常。 */
class ScanIndexReaderTest {

    private static final String H = ScanIndex.HEADER;

    private static List<String> lines(String text) throws IOException {
        return ScanIndex.readLines(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static void assertRejects(String text, String messagePart) throws IOException {
        List<String> l = lines(text);
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> ScanIndex.parseSubscribers("t", l));
        assertTrue(e.getMessage().contains(messagePart), e.getMessage());
    }

    @Test
    void readsSubscribers() throws IOException {
        List<ScanIndex.Subscriber> got = ScanIndex.parseSubscribers("t", lines(H + "\nCLIENT\ta.A\nBOTH\ta.B$1\nBOTH\ta.C\n"));
        assertEquals(Compat.listOf(
                new ScanIndex.Subscriber(SubscriberSide.CLIENT, "a.A"),
                new ScanIndex.Subscriber(SubscriberSide.BOTH, "a.B$1"),
                new ScanIndex.Subscriber(SubscriberSide.BOTH, "a.C")), got);
    }

    @Test
    void acceptsCrlf() throws IOException {
        assertEquals(Compat.listOf(
                new ScanIndex.Subscriber(SubscriberSide.BOTH, "a.B"),
                new ScanIndex.Subscriber(SubscriberSide.CLIENT, "a.C")),
                ScanIndex.parseSubscribers("t", lines(H + "\r\nBOTH\ta.B\r\nCLIENT\ta.C\r\n")));
    }

    @Test
    void rejectsEmptyFile() throws IOException {
        assertRejects("", "空文件");
    }

    @Test
    void rejectsHeaderOnly() throws IOException {
        assertRejects(H + "\n", "一个类都没有");
    }

    @Test
    void rejectsWrongHeader() throws IOException {
        assertRejects("# kuvalich scan index v2\nBOTH\ta.B\n", "首行");
        assertRejects("BOTH\ta.B\n", "首行");
    }

    @Test
    void rejectsBlankLine() throws IOException {
        assertRejects(H + "\nBOTH\ta.B\n\nBOTH\ta.C\n", "空行");
    }

    @Test
    void rejectsUnsortedAndDuplicate() throws IOException {
        assertRejects(H + "\nBOTH\ta.C\nCLIENT\ta.B\n", "没有按类名排序");
        assertRejects(H + "\nBOTH\ta.B\nCLIENT\ta.B\n", "重复");
    }

    @Test
    void rejectsBadNames() throws IOException {
        assertRejects(H + "\nBOTH\ta/B\n", "不是合法的类名");
        assertRejects(H + "\nBOTH\ta.B \n", "不是合法的类名");
        assertRejects(H + "\nBOTH\t\n", "不是合法的类名");
    }

    @Test
    void rejectsMalformedLines() throws IOException {
        assertRejects(H + "\na.B\n", "端<TAB>类名");
        assertRejects(H + "\nBOTH a.B\n", "端<TAB>类名");
        assertRejects(H + "\nBOTH\ta.B\textra\n", "端<TAB>类名");
        assertRejects(H + "\nSERVER\ta.B\n", "BOTH 或 CLIENT");
        assertRejects(H + "\nboth\ta.B\n", "BOTH 或 CLIENT");
    }

    @Test
    void missingResourceThrows() {
        // 真清单现在由 common 自己生成、单测类路径上就有，换一个不存在的名字验「缺文件就抛异常」
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> ScanIndex.readResource("missing-for-test.idx"));
        assertTrue(e.getMessage().contains("找不到类清单"), e.getMessage());
    }

    @Test
    void renderedTextRoundTrips() throws IOException {
        List<ScanIndex.Subscriber> subs = Compat.listOf(
                new ScanIndex.Subscriber(SubscriberSide.BOTH, "b.X"),
                new ScanIndex.Subscriber(SubscriberSide.CLIENT, "a.Y"));
        String text = ScanIndex.renderSubscribers(subs);
        assertEquals(H + "\nCLIENT\ta.Y\nBOTH\tb.X\n", text);
        assertEquals(Compat.listOf(subs.get(1), subs.get(0)), ScanIndex.parseSubscribers("t", lines(text)));
    }
}
