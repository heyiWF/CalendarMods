package org.mods.themes;

import static org.junit.Assert.*;
import java.util.ArrayDeque;
import org.junit.Test;

public final class StudioConnectivityTest {
    private final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
    private long now;
    private boolean reachable;
    private final StudioConnectivity checks = new StudioConnectivity(tasks::add, () -> now, () -> reachable);

    @Test public void missingMetadataSharesProbesAndRecoversAfterFailure() {
        assertFalse(checks.online(null));
        assertFalse(checks.online(null));
        assertEquals(1, tasks.size());
        tasks.remove().run();
        now = 9999;
        assertFalse(checks.online(null));
        assertTrue(tasks.isEmpty());
        now++;
        reachable = true;
        assertFalse(checks.online(null));
        tasks.remove().run();
        assertTrue(checks.online(null));
        now += 29999;
        assertTrue(checks.online(null));
        assertTrue(tasks.isEmpty());
        now++;
        reachable = false;
        assertTrue(checks.online(null));
        tasks.remove().run();
        assertFalse(checks.online(null));
    }

    @Test public void changedNetworkDiscardsInFlightAndCachedSuccess() {
        reachable = true;
        assertFalse(checks.online("first"));
        assertFalse(checks.online("second"));
        tasks.remove().run();
        assertFalse(checks.online("second"));
        tasks.remove().run();
        assertTrue(checks.online("second"));
        assertFalse(checks.online("third"));
        assertEquals(1, tasks.size());
    }
}
