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

/** A transient, offline Studio preview. No theme installation or persisted URI grants. */
public final class StudioPreviewActivity extends ComponentActivity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final Set<String> ASSETS = new HashSet<>(Arrays.asList(
            "player.html", "player.js", "render.js", "templates.js", "pack.js",
            "glass.js", "optics.js", "fields.js", "material.js", "tyme.mjs"));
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
    @SuppressLint("SetJavaScriptEnabled")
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
        WebSettings settings = preview.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setJavaScriptEnabled(true);
        preview.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String name = url.getLastPathSegment();
                if ("GET".equals(request.getMethod()) && "https".equals(url.getScheme())
                        && HOST.equals(url.getAuthority()) && ASSETS.contains(name)
                        && ("/studio/" + name).equals(url.getEncodedPath())) {
                    try {
                        String type = name.endsWith(".html") ? "text/html" : "text/javascript";
                        return new WebResourceResponse(type, "UTF-8", getAssets().open("mods_studio/" + name));
                    } catch (IOException ignored) {
                        // Never fall through to the network for missing modules.
                    }
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
                        new ByteArrayInputStream(new byte[0]));
            }
        });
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
