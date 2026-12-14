package org.mods.themes;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntConsumer;

/** Bounded full snapshot. Never follow a URL supplied by a theme. All IO runs off the UI thread. */
public final class ThemeFeed {
    public static final int MAX_BYTES = 1024 * 1024;
    public final int revision, schema;
    public final String json;
    public final Map<String, Item> items;

    public static final class Item {
        public final String id, renderer;
        public final int version;
        public final boolean listed;
        public final JSONObject manifest, assets, details;

        private Item(JSONObject row, int schema) throws JSONException {
            if (schema == 2) {
                only(row, "listed", "manifest", "assets", "details");
                details = row.getJSONObject("details");
                only(details, "description", "updated", "bytes", "fonts", "design");
                check(((String) details.get("description")).length() <= 1000);
                check(((String) details.get("updated")).matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"));
                check(((String) details.get("design")).matches("(?:[a-f0-9]{64})?"));
                int fonts = (Integer) details.get("fonts"), size = (Integer) details.get("bytes");
                check(fonts >= 0 && fonts <= 8 && size > 0 && size <= 82 * MAX_BYTES);
            } else {
                only(row, "listed", "manifest", "assets");
                details = new JSONObject();
            }
            listed = (Boolean) row.get("listed");
            manifest = row.getJSONObject("manifest");
            assets = row.getJSONObject("assets");
            id = (String) manifest.get("id");
            renderer = (String) manifest.get("renderer");
            version = (Integer) manifest.get("version");
            check(version > 0 && id.length() <= 120 && id.matches("[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+"));
        }
    }

    public ThemeFeed(String product, String json, ThemeFeed previous) throws JSONException {
        check(json.getBytes(StandardCharsets.UTF_8).length <= 2 * MAX_BYTES);
        JSONTokener tokens = new JSONTokener(json);
        JSONObject root = new JSONObject(tokens);
        check(tokens.nextClean() == 0);
        only(root, "product", "schemaVersion", "revision", "items");
        schema = (Integer) root.get("schemaVersion");
        check(product.equals(root.get("product")) && (schema == 1 || schema == 2));
        check(schema == 2 || (previous == null || previous.schema == 1));
        if (schema == 1) check(json.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
        revision = (Integer) root.get("revision");
        check(revision >= 0 && (previous == null || revision >= previous.revision));
        JSONArray rows = root.getJSONArray("items");
        check(rows.length() <= 200);
        Map<String, Item> entries = new LinkedHashMap<>();
        for (int i = 0; i < rows.length(); i++) {
            Item item = new Item(rows.getJSONObject(i), schema);
            check(entries.put(item.id, item) == null);
            Item old = previous == null ? null : previous.items.get(item.id);
            if (old != null) {
                check(old.renderer.equals(item.renderer) && item.version >= old.version);
                if (item.version == old.version) {
                    if (previous.schema == schema) check(equal(old.details, item.details));
                    check(equal(old.manifest, item.manifest) && equal(old.assets, item.assets));
                }
            }
        }
        if (previous != null) {
            // Withdrawals are explicit. A truncated response must never evict local designs.
            check(entries.keySet().containsAll(previous.items.keySet()));
            if (previous.schema == schema && revision == previous.revision) check(equal(root, new JSONObject(previous.json)));
        }
        this.json = json;
        items = Collections.unmodifiableMap(entries);
    }

    private static boolean equal(Object a, Object b) throws JSONException {
        if (a instanceof JSONObject && b instanceof JSONObject) {
            JSONObject x = (JSONObject) a, y = (JSONObject) b;
            if (x.length() != y.length()) return false;
            for (Iterator<String> it = x.keys(); it.hasNext();) {
                String key = it.next();
                if (!y.has(key) || !equal(x.get(key), y.get(key))) return false;
            }
            return true;
        }
        if (a instanceof JSONArray && b instanceof JSONArray) {
            JSONArray x = (JSONArray) a, y = (JSONArray) b;
            if (x.length() != y.length()) return false;
            for (int i = 0; i < x.length(); i++) if (!equal(x.get(i), y.get(i))) return false;
            return true;
        }
        return a.equals(b);
    }

    public static void only(JSONObject value, String... keys) {
        for (Iterator<String> it = value.keys(); it.hasNext();) check(Arrays.asList(keys).contains(it.next()));
    }

    private static void check(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid theme feed");
    }

    public static ThemeFeed fetch(String origin, String product, ThemeFeed previous)
            throws IOException, JSONException {
        String etag = previous == null || previous.schema < 2 ? null : "\"" + product + "-v2-" + previous.revision + "\"";
        byte[] data = get(origin, "/v2/catalog", 2 * MAX_BYTES, etag, null);
        if (data == null) return previous;
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        ThemeFeed result = new ThemeFeed(product, text, previous);
        check(result.schema == 2);
        return result;
    }

    public static byte[] asset(String origin, String digest, int bytes, IntConsumer progress)
            throws IOException {
        check(digest.matches("[0-9a-f]{64}") && bytes > 0 && bytes <= 24 * 1024 * 1024);
        byte[] data = get(origin, "/v1/assets/" + digest, bytes, null, progress);
        if (data.length != bytes || !sha256(data).equals(digest)) throw new IOException("Asset integrity failure");
        return data;
    }

    static String sha256(byte[] data) {
        try {
            StringBuilder out = new StringBuilder(64);
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) {
                out.append(Character.forDigit((b & 255) >>> 4, 16)).append(Character.forDigit(b & 15, 16));
            }
            return out.toString();
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static byte[] get(String origin, String path, int limit, String etag, IntConsumer progress)
            throws IOException {
        URL url = new URL(origin + path);
        check("https".equals(url.getProtocol()) && url.getUserInfo() == null && !url.getHost().isEmpty());
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(12000);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept-Encoding", "identity");
            if (etag != null) connection.setRequestProperty("If-None-Match", etag);
            int status = connection.getResponseCode();
            if (status == 304 && etag != null) return null;
            if (status != 200 || connection.getContentLengthLong() > limit) throw new IOException("Invalid theme response: " + status);
            try (InputStream in = connection.getInputStream()) {
                return read(in, limit, progress);
            }
        } finally { connection.disconnect(); }
    }

    static byte[] read(InputStream in, int limit, IntConsumer progress) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        long start = System.nanoTime();
        for (int n; (n = in.read(buffer)) != -1;) {
            if (n > limit - output.size() || System.nanoTime() - start > 90_000_000_000L)
                throw new IOException("Theme download exceeded limit");
            output.write(buffer, 0, n);
            if (progress != null) progress.accept(output.size());
        }
        return output.toByteArray();
    }
}
