package org.mods.themes;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import java.nio.charset.StandardCharsets;

/** Requested only by visible status layers on WebView's request thread. No network identifiers. */
final class StudioDeviceStatus {
    private StudioDeviceStatus() {}

    static byte[] snapshot(Context context) {
        int percent = -1;
        boolean charging = false;
        try {
            Intent info = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (info != null && info.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) {
                int level = info.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = info.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
                if (scale > 0 && level >= 0 && level <= scale) percent = Math.round(100f * level / scale);
                charging = info.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        == BatteryManager.BATTERY_STATUS_CHARGING;
            }
        } catch (RuntimeException unavailable) {
            // A missing battery or restricted broadcast must not mask connectivity.
        }
        String json = "{\"network\":\"" + network(context) + "\",\"battery\":" + percent
                + ",\"charging\":" + charging + "}";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private static String network(Context context) {
        try {
            ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
            if (manager == null) return "unknown";
            Network active = manager.getActiveNetwork();
            if (active == null) return "offline";
            NetworkCapabilities caps = manager.getNetworkCapabilities(active);
            if (caps == null) return "unknown";
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return "offline";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                int dbm = caps.getSignalStrength();
                if (dbm != Integer.MIN_VALUE && dbm < -75) return "weak";
                if (dbm != Integer.MIN_VALUE && dbm < -60) return "fair";
                return "wifi";
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "mobile";
            return "other";
        } catch (RuntimeException unavailable) {
            return "unknown";
        }
    }
}
