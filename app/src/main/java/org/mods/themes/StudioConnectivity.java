package org.mods.themes;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/** One background check shared by all Studio surfaces, only when Android cannot identify the network. */
final class StudioConnectivity {
    private final Executor worker;
    private final LongSupplier clock;
    private final BooleanSupplier probe;
    private Object network;
    private boolean online;
    private boolean pending;
    private long expires;

    StudioConnectivity(Executor worker, LongSupplier clock, BooleanSupplier probe) {
        this.worker = worker;
        this.clock = clock;
        this.probe = probe;
    }

    synchronized boolean online(Object active) {
        if (!Objects.equals(network, active)) {
            network = active;
            online = false;
            expires = 0;
        }
        if (!pending && clock.getAsLong() >= expires) {
            pending = true;
            worker.execute(() -> {
                boolean result = false;
                try {
                    result = probe.getAsBoolean();
                } finally {
                    synchronized (StudioConnectivity.this) {
                        pending = false;
                        if (Objects.equals(network, active)) {
                            online = result;
                            expires = clock.getAsLong() + (result ? 30_000 : 10_000);
                        }
                    }
                }
            });
        }
        return online;
    }

    static boolean checkInternet() {
        return reachable("https://connectivitycheck.platform.hicloud.com/generate_204")
                || reachable("https://www.google.com/generate_204");
    }

    private static boolean reachable(String endpoint) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setConnectTimeout(1800);
            connection.setReadTimeout(1800);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("User-Agent", "ConnectivityCheck");
            return connection.getResponseCode() == HttpURLConnection.HTTP_NO_CONTENT;
        } catch (IOException | RuntimeException unavailable) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
