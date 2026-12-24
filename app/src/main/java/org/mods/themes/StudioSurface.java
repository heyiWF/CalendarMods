package org.mods.themes;

import android.content.Context;
import android.view.MotionEvent;
import android.webkit.WebView;
import android.widget.FrameLayout;

/** Only interactive regions own a touch stream. Blank space stays with the host. */
@android.annotation.SuppressLint("ViewConstructor") // Requires a verified, installed theme id. Never inflated from XML.
public final class StudioSurface extends FrameLayout {
    private final String key;
    private WebView browser;
    private final StudioInteraction interaction;

    private static String mode(Context context, String id) {
        if(!StudioFiles.custom(context,id)) return "author";
        return "manual"+(StudioFiles.choice(context,id,true).isEmpty()?"":"zh")
                +(StudioFiles.choice(context,id,false).isEmpty()?"":"other");
    }

    public StudioSurface(Context context, String id, int version) {
        super(context);
        key = key(context,id,version);
        browser = new WebView(context);
        interaction = StudioPreviewActivity.configure(browser,id,version);
        addView(browser, new LayoutParams(-1,-1));
        browser.loadUrl("https://appassets.androidplatform.net/studio/player.html?installed="+mode(context,id));
    }
    private static String key(Context context,String id,int version) {
        return id+"."+version+":"+mode(context,id)+":"+StudioFiles.choice(context,id,true)
                +":"+StudioFiles.choice(context,id,false)+":"+StudioFiles.rules(context,id)+":"+StudioFiles.typography(context,id)+":"+StudioStyles.signature(context,id);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (browser == null) return false;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (!interaction.hit(event.getX(),event.getY())) return false;
            if (getParent()!=null) getParent().requestDisallowInterceptTouchEvent(true);
        }
        return super.dispatchTouchEvent(event);
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if(browser!=null) {
            if(visibility==VISIBLE) browser.onResume();
            else browser.onPause();
        }
    }
    public void release() {
        if(browser==null)return;
        removeView(browser);
        browser.destroy();
        browser=null;
    }
    public static void bind(FrameLayout host,String id,int version) {
        Context context=host.getContext();
        boolean show=StudioFiles.installed(context,id,version);
        for(int i=host.getChildCount()-1;i>=0;i--){
            if(host.getChildAt(i) instanceof StudioSurface){
                StudioSurface view=(StudioSurface)host.getChildAt(i);
                if(show && view.key.equals(key(context,id,version)))return;
                host.removeView(view);
                view.release();
            }
        }
        if(show)host.addView(new StudioSurface(context,id,version),new LayoutParams(-1,-1));
    }
}
