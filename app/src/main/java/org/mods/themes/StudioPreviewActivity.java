package org.mods.themes;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** A transient, locally rendered Studio preview. No theme installation or persisted URI grants. */
public final class StudioPreviewActivity extends ComponentActivity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final Set<String> ASSETS = new HashSet<>(Arrays.asList(
            "agenda.js", "calendar.js", "calendar-flow.js", "player-ui.js", "style-spec.js",
            "theme-settings.js", "tyme-fields.js", "tyme-records.js",
            "interaction-spec.js", "interactions.js", "weather.js", "qweather-paths.js", "material-web.js",
            "player.html", "player.js", "status.js", "status-paths.js", "render.js", "templates.js", "pack.js",
            "typography.js", "element-spec.js", "elements.js", "material-shapes.js", "contour.js", "glass.js", "optics.js", "fields.js", "material.js", "tyme.mjs"));
    private WebView preview;
    private ValueCallback<Uri[]> selection;

    public static void open(Context context, String kind) {
        context.startActivity(new Intent(context, StudioPreviewActivity.class).putExtra("kind", kind));
    }

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                ValueCallback<Uri[]> callback = selection;
                selection = null;
                if (callback != null) callback.onReceiveValue(uri != null && "content".equals(uri.getScheme())
                        ? new Uri[]{uri} : null);
            });

    // Only the bundled modules can execute. No JS bridge, file URLs, network or remote navigation.
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String kind = getIntent().getStringExtra("kind");
        if (!"pro".equals(kind) && !"calendar".equals(kind)) kind = "clock";
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(16, 17, 26));
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        root.setOnApplyWindowInsetsListener((view, bars) -> {
            Insets safe = bars.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return WindowInsets.CONSUMED;
        });
        preview = new WebView(this);
        root.addView(preview, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        setContentView(root);
        configure(preview,null,0);
        preview.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (selection != null) return false;
                selection = callback;
                try {
                    picker.launch(new String[]{"*/*"});
                } catch (android.content.ActivityNotFoundException missingPicker) {
                    selection = null;
                    callback.onReceiveValue(null);
                }
                return true;
            }
        });
        preview.loadUrl("https://" + HOST + "/studio/player.html?kind=" + kind);
    }

    @SuppressLint("SetJavaScriptEnabled")
    static StudioInteraction configure(WebView preview,String id,int version) {
        StudioInteraction interaction = new StudioInteraction(preview);
        StudioWeather weather = new StudioWeather(preview.getContext());
        WebSettings settings = preview.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setJavaScriptEnabled(true);
        preview.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String name = url.getLastPathSegment();
                if ("https".equals(url.getScheme())
                        && HOST.equals(url.getAuthority())
                        && ("/studio/" + name).equals(url.getEncodedPath())) {
                    try {
                        if ("POST".equals(request.getMethod()) && !request.isForMainFrame()) {
                            org.json.JSONObject change = localChange(request);
                            if ("browse.json".equals(name)) {
                                openInBrowser(view, change.getString("url"));
                                return json("{\"ok\":true}");
                            }
                            if (id != null && "agenda.json".equals(name))
                                return json(StudioAgenda.edit(view.getContext(), change).toString());
                        }
                        if (!"GET".equals(request.getMethod())) throw new IOException();
                        if (id != null && "agenda.json".equals(name))
                            return json(StudioAgenda.read(view.getContext(), url.getQueryParameter("day")).toString());
                        if (id != null && "settings.json".equals(name))
                            return json(StudioStyles.values(view.getContext(), id, version));
                        if ("interaction.json".equals(name)) {
                            interaction.update(url.getEncodedQuery());
                            return json("{}");
                        }
                        if ("weather.json".equals(name)) return json(weather.snapshot(url, id, version).toString());
                        if ("cities.json".equals(name)) return json(weather.cities(url).toString());
                        if ("status.json".equals(name)) {
                            return new WebResourceResponse("application/json", "UTF-8",
                                    new ByteArrayInputStream(StudioDeviceStatus.snapshot(view.getContext(),
                                            !"battery".equals(url.getEncodedQuery()))));
                        }
                        if(id!=null && "installed.mods".equals(name))
                            return new WebResourceResponse("application/octet-stream", null,
                                    StudioFiles.open(view.getContext(),id,version));
                        if(id!=null && "typography.json".equals(name)){
                            byte[] data=StudioFiles.typography(view.getContext(),id).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                            return new WebResourceResponse("application/json","UTF-8",new ByteArrayInputStream(data));
                        }
                        if(id!=null && ("time.font".equals(name)||"date.font".equals(name)||"supporting.font".equals(name))){
                            String key=name.substring(0,name.length()-5);
                            String hash=StudioFiles.rules(view.getContext(),id).getJSONObject(key).getString("font");
                            return new WebResourceResponse("application/octet-stream",null,
                                    new java.io.FileInputStream(StudioFiles.asset(view.getContext(),hash)));
                        }
                        if(id!=null && ("zh.font".equals(name)||"other.font".equals(name))){
                            String digest=StudioFiles.choice(view.getContext(),id,"zh.font".equals(name));
                            return new WebResourceResponse("application/octet-stream", null,
                                    new java.io.FileInputStream(StudioFiles.asset(view.getContext(),digest)));
                        }
                        if(!ASSETS.contains(name))throw new IOException();
                        String type = name.endsWith(".html") ? "text/html" : "text/javascript";
                        return new WebResourceResponse(type, "UTF-8", view.getContext().getAssets().open("mods_studio/" + name));
                    } catch (IOException | org.json.JSONException | RuntimeException ignored) {
                        // Never fall through to the network for missing modules.
                    }
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
                        new ByteArrayInputStream(new byte[0]));
            }
        });
        return interaction;
    }

    private static org.json.JSONObject localChange(WebResourceRequest request) throws org.json.JSONException {
        for (java.util.Map.Entry<String, String> entry : request.getRequestHeaders().entrySet()) {
            if (!"X-Studio-Edit".equalsIgnoreCase(entry.getKey())) continue;
            String value = entry.getValue();
            StudioFiles.check(value != null && value.length() <= 24576);
            return new org.json.JSONObject(Uri.decode(value));
        }
        throw new IllegalArgumentException("Missing local action");
    }

    // Links are confirmed by the bundled player. Never navigate the WebView
    // or accept app intents, credentials, file URLs or arbitrary schemes.
    static Intent browserIntent(String raw) {
        java.net.URI address = java.net.URI.create(raw);
        String scheme = address.getScheme();
        StudioFiles.check(raw.length() <= 8192 && ("https".equals(scheme) || "http".equals(scheme))
                && address.getHost() != null && address.getRawUserInfo() == null
                && address.getPort() != 0 && address.getPort() <= 65535);
        return new Intent(Intent.ACTION_VIEW, Uri.parse(raw)).addCategory(Intent.CATEGORY_BROWSABLE);
    }

    private static void openInBrowser(WebView view, String raw) {
        Intent intent = browserIntent(raw);
        view.post(() -> {
            if (!view.isAttachedToWindow() || !view.isShown()) return;
            try {
                view.getContext().startActivity(intent);
            } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
                android.widget.Toast.makeText(view.getContext(), ThemeDetails.chinese(view.getContext())
                        ? "无法打开网页" : "Cannot open website", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static WebResourceResponse json(String value) {
        return new WebResourceResponse("application/json", "UTF-8", new ByteArrayInputStream(
                value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Override protected void onPause() {
        preview.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        preview.onResume();
    }

    @Override protected void onDestroy() {
        if (selection != null) selection.onReceiveValue(null);
        selection = null;
        ((ViewGroup) preview.getParent()).removeView(preview);
        preview.destroy();
        super.onDestroy();
    }
}
