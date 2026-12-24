package org.mods.themes;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewTreeObserver;
import android.webkit.WebView;

import androidx.activity.BackEventCompat;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.OnBackPressedDispatcherOwner;
import androidx.activity.ViewTreeOnBackPressedDispatcherOwner;

/** Tracks only normalized hit bounds and whether the local player can pop. */
final class StudioInteraction extends OnBackPressedCallback implements
        View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private final WebView view;
    private final Rect visible = new Rect();
    private int[] regions = new int[0];
    private int sequence;
    private boolean canPop, modal;

    StudioInteraction(WebView view) {
        super(false);
        this.view = view;
        view.addOnAttachStateChangeListener(this);
        if (view.isAttachedToWindow()) onViewAttachedToWindow(view);
    }

    void update(String query) {
        // A title-only calendar can report four independent buttons.
        if (query == null || query.length() > 24000) return;
        String[] data = query.split(",");
        if (data.length < 3 || data.length > 3 + 4 * (160 * 4 + 1) || (data.length-3)%4 != 0) return;
        int seq = Integer.parseInt(data[0]);
        int[] bounds = new int[data.length-3];
        for (int i=0; i<bounds.length; i++) bounds[i] = Integer.parseInt(data[i+3]);
        view.post(() -> {
            if (seq <= sequence) return;
            sequence = seq;
            modal = "1".equals(data[2]);
            canPop = "1".equals(data[1]);
            regions = bounds;
            onPreDraw();
        });
    }

    boolean hit(float x, float y) {
        if (modal) return true;
        float px = x*10000/view.getWidth(), py = y*10000/view.getHeight();
        for (int i=0; i<regions.length; i+=4) {
            if (px>=regions[i] && px<=regions[i+2] && py>=regions[i+1] && py<=regions[i+3]) return true;
        }
        return false;
    }

    @Override public void onViewAttachedToWindow(View v) {
        OnBackPressedDispatcherOwner owner = ViewTreeOnBackPressedDispatcherOwner.get(v);
        if (owner != null) owner.getOnBackPressedDispatcher().addCallback(this);
        v.getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override public void onViewDetachedFromWindow(View v) {
        v.getViewTreeObserver().removeOnPreDrawListener(this);
        setEnabled(false);
        remove();
    }

    @Override public boolean onPreDraw() {
        // Adjacent pager items can remain attached. They must not steal Back.
        boolean active = canPop && view.isShown() && view.hasWindowFocus()
                && view.getGlobalVisibleRect(visible) && visible.width()*2 > view.getWidth();
        if (active != isEnabled()) setEnabled(active);
        return true;
    }

    @Override public void handleOnBackStarted(BackEventCompat e) { handleOnBackProgressed(e); }
    @Override public void handleOnBackProgressed(BackEventCompat e) {
        view.evaluateJavascript("window.studioBack?.('progress',"+e.getProgress()+","+e.getSwipeEdge()+")",null);
    }
    @Override public void handleOnBackCancelled() {
        view.evaluateJavascript("window.studioBack?.('cancel')",null);
    }
    @Override public void handleOnBackPressed() {
        view.evaluateJavascript("window.studioBack?.('commit')",null);
    }
}
