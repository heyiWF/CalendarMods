package org.mods.themes;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Runs on an isolated test application id. Exercises the real packaged player and GPU fallback. */
public final class StudioAcceptance extends Instrumentation {
    private String kind;
    private boolean interactive;
    private WebView web;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        kind=args==null?"clock":args.getString("kind","clock");
        interactive=args!=null && "true".equals(args.getString("interactive"));
        start();
    }

    private WebView browser(View view) {
        if (view instanceof WebView) return (WebView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) {
                WebView child=browser(group.getChildAt(i));
                if(child!=null)return child;
            }
        }
        return null;
    }

    private String evaluate(String expression) throws Exception {
        ArrayBlockingQueue<String> result=new ArrayBlockingQueue<>(1);
        runOnMainSync(()->web.evaluateJavascript(expression, result::offer));
        String value=result.poll(15,TimeUnit.SECONDS);
        if(value==null)throw new AssertionError("WebView timed out");
        return value;
    }

    private void waitFor(String expression) throws Exception {
        long end=SystemClock.elapsedRealtime()+25000;
        do {
            if("true".equals(evaluate("Boolean("+expression+")")))return;
            SystemClock.sleep(200);
        } while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError(expression+" "+evaluate("document.body?.innerText?.slice(0,160)"));
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        StudioPreviewActivity activity=null;
        try {
            Intent intent=new Intent(getTargetContext(),StudioPreviewActivity.class)
                    .putExtra("kind",kind).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity=(StudioPreviewActivity)startActivitySync(intent);
            View root=activity.getWindow().getDecorView();
            runOnMainSync(()->web=browser(root));
            waitFor("document.querySelector('#presets')?.options.length===4");
            String select="document.querySelector('#presets')";
            for(int i=0;i<4;i++){
                evaluate(select+".selectedIndex="+i+";"+select+".dispatchEvent(new Event('change'))");
                waitFor("document.querySelector('#screen').width===1080");
            }
            evaluate(select+".selectedIndex="+("clock".equals(kind)?0:1)+";"+select+".dispatchEvent(new Event('change'))");
            waitFor("document.querySelector('#screen').dataset.engine");
            String engine=evaluate("document.querySelector('#screen').dataset.engine");
            evaluate("document.querySelector('#layout').click()");
            waitFor("Math.abs(document.querySelector('#screen').width / document.querySelector('#screen').height"
                    + " - window.screen.width / window.screen.height) < 0.01");
            evaluate("document.querySelector('#layout').click();document.querySelector('#freeze').click()");
            String js;
            try(java.io.InputStream in=getContext().getAssets().open("studio-test.js");
                java.io.ByteArrayOutputStream buffer=new java.io.ByteArrayOutputStream()){
                byte[] chunk=new byte[4096];
                for(int n;(n=in.read(chunk))>0;)buffer.write(chunk,0,n);
                js=buffer.toString("UTF-8");
            }
            evaluate(js);
            waitFor("window.studioResult");
            String metrics=evaluate("window.studioResult");
            if(!metrics.startsWith("[\"PASS\""))throw new AssertionError(metrics);
            if (interactive) {
                Bundle ready=new Bundle();
                ready.putString("stream","Open a local .mods file in the picker within 90 seconds.\n");
                sendStatus(1,ready);
                for(int i=0;i<180;i++){
                    if("true".equals(evaluate("document.querySelector('#presets').value===''")))break;
                    SystemClock.sleep(500);
                }
                waitFor("document.querySelector('#presets').value===''");
                SystemClock.sleep(4000);
            }
            result.putString("stream","PASS "+kind+" "+engine+" "+metrics+"\n");
        } catch(Throwable failure) {
            result.putString("stream","FAIL "+android.util.Log.getStackTraceString(failure));
        } finally {
            if(activity!=null)runOnMainSync(activity::finish);
            finish(result.getString("stream","").startsWith("PASS")?-1:0,result);
        }
    }
}
