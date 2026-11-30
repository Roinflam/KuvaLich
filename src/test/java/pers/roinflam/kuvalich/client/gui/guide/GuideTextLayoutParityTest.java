package pers.roinflam.kuvalich.client.gui.guide;

import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 指南正文折行和 1.20.1 对拍：中英各三篇、三种行宽，逐行的片段位置、宽度、文字都要一样。
 * 期望值是 1.20.1（2.9.0）的 GuideTextLayout / GuideMarkup 跑同一份用例得出的摘要。
 */
class GuideTextLayoutParityTest {

    private static final String CONTENT = "src/main/resources/assets/kuvalich/guide";

    // 用例 → 输出摘要、行数（含片段行）
    private static final String[][] EXPECTED = {
            {"zh_cn/requiem#0@96", "a0b907981abe01ed308df5ee05e7ccc1db57583f", "243"},
            {"zh_cn/requiem#0@180", "dca83d1ceede034090f46356b3f41529de95e161", "197"},
            {"zh_cn/requiem#0@292", "c89eaa5a8bcc854a54540b94aaa78afaac089350", "177"},
            {"zh_cn/requiem#1@96", "c192429bdef1c0c8f077dceaabb769f7e9b10799", "298"},
            {"zh_cn/requiem#1@180", "44dfaa52636fe33f9acffe9dbbe0ff67a2cb7016", "249"},
            {"zh_cn/requiem#1@292", "d470410abf9992442d4740cfc2f4516d11ddab27", "229"},
            {"zh_cn/enemies#0@96", "d47ea45afec27133594ad729e2f626d902871363", "239"},
            {"zh_cn/enemies#0@180", "d08621f01f33f0d51932f6885a9bc95163322533", "188"},
            {"zh_cn/enemies#0@292", "a22e48367f68934050d6c40f337aca3b408fab9f", "174"},
            {"en_us/requiem#0@96", "893f9281a511085e0ee3343403fd8e2504b7c801", "258"},
            {"en_us/requiem#0@180", "ddc3b03c9d260ff5c0fd0c2523439bcb559984aa", "181"},
            {"en_us/requiem#0@292", "2cb9be1f10396490e819c72974cf0e0dbe287113", "149"},
            {"en_us/requiem#1@96", "e9a40efc1ec6bc462305853185e8c3a3bc6240d9", "408"},
            {"en_us/requiem#1@180", "80ec5493a98fbfb204a82b5809c1039eaf8e9aa0", "289"},
            {"en_us/requiem#1@292", "cb54f930b2e8f90ece492ba06fbdf0288879874a", "247"},
            {"en_us/enemies#0@96", "7f4909bbd1450ae3ea3140ebdc5967f0a92f935c", "339"},
            {"en_us/enemies#0@180", "5868834c16a1be686a7a16e99a1c5252d4e57919", "234"},
            {"en_us/enemies#0@292", "d9c5dc4bdfe4ac55e8ed9a9b089f6b6bb6369e39", "191"},
    };

    @BeforeAll
    static void boot() {
        // 链接上的 ItemStack.EMPTY 要用到方块表
        Bootstrap.register();
    }

    @Test
    void wrapMatches1201() throws Exception {
        int k = 0;
        for (String[] c : GuideTextLayoutParityCases.CASES) {
            List<String> texts = GuideTextLayoutParityCases.texts(CONTENT, c[0], c[1], Integer.parseInt(c[2]));
            for (int width : GuideTextLayoutParityCases.WIDTHS) {
                String[] want = EXPECTED[k++];
                String name = c[0] + "/" + c[1] + "#" + c[2] + "@" + width;
                assertEquals(want[0], name);
                String dump = GuideTextLayoutParityCases.dump(texts, width);
                assertEquals(want[2], String.valueOf(dump.split("\n", -1).length - 1), name);
                assertEquals(want[1], GuideTextLayoutParityCases.sha1(dump), name);
            }
        }
        assertEquals(EXPECTED.length, k);
    }
}
