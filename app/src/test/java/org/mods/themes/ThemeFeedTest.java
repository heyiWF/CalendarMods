package org.mods.themes;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import static org.junit.Assert.*;

public class ThemeFeedTest {
    private static final String ROW = "{\"listed\":true,\"assets\":{},\"manifest\":{\"id\":\"org.demo\",\"version\":1,\"renderer\":\"a\"}}";
    private static String feed(int rev, String row) {
        return "{\"product\":\"demo\",\"schemaVersion\":1,\"revision\":" + rev + ",\"items\":[" + row + "]}";
    }

    @Test public void immutableVersionsAndExplicitWithdrawals() throws Exception {
        ThemeFeed old = new ThemeFeed("demo", feed(2, ROW), null);
        for (String invalid : new String[] {feed(1, ROW), feed(3, ""), feed(3, ROW + "," + ROW),
                feed(3, ROW.replace("\"a\"", "\"b\"")), feed(3, ROW.replace("{}", "{\"image\":1}")),
                feed(2, ROW.replace("true","false")), feed(2, ROW) + "garbage"}) {
            assertThrows(Exception.class, () -> new ThemeFeed("demo", invalid, old));
        }
        assertThrows(Exception.class, () -> new ThemeFeed("other", old.json, null));
        ThemeFeed next = new ThemeFeed("demo", feed(3, ROW.replace("true","false").replace("version\":1","version\":2")), old);
        assertFalse(next.items.get("org.demo").listed);
        assertThrows(Exception.class, () -> new ThemeFeed("demo", feed(4, ROW), next));
    }

    @Test public void boundedTransportAndIntegrity() throws Exception {
        byte[] bytes = {97,98,99};
        assertArrayEquals(bytes, ThemeFeed.read(new ByteArrayInputStream(bytes), 3, null));
        assertThrows(IOException.class, () -> ThemeFeed.read(new ByteArrayInputStream(bytes), 2, null));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", ThemeFeed.sha256(bytes));
        assertThrows(IllegalArgumentException.class, () -> ThemeFeed.fetch("http://example.invalid", "demo", null));
    }
}
