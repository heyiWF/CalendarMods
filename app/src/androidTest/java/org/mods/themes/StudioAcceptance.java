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
    private String kind, endpoint, cert, phase;
    private StudioSurface mounted;
    private boolean interactive, checkInternet, checkWeather;
    private WebView web;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        kind=args==null?"clock":args.getString("kind","clock");
        interactive=args!=null && "true".equals(args.getString("interactive"));
        if (args!=null) { phase=args.getString("phase"); endpoint=args.getString("endpoint"); cert=args.getString("cert"); }
        checkWeather=args!=null && "true".equals(args.getString("checkWeather"));
        checkInternet=args!=null && "true".equals(args.getString("checkInternet"));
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

    private void exerciseStore(StudioPreviewActivity activity, String endpoint, String cert) throws Exception {
        if (!endpoint.matches("https://127[.]0[.]0[.]1:18(843|844)") ||
                !getTargetContext().getPackageName().contains(".glyphtest"))
            throw new IllegalArgumentException("Use the isolated loopback test build");
        java.security.KeyStore keys=java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType());
        keys.load(null);
        keys.setCertificateEntry("fixture",java.security.cert.CertificateFactory.getInstance("X.509")
                .generateCertificate(new java.io.ByteArrayInputStream(android.util.Base64.decode(cert,0))));
        javax.net.ssl.TrustManagerFactory trust=javax.net.ssl.TrustManagerFactory.getInstance(
                javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(keys);
        javax.net.ssl.SSLContext tls=javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null,trust.getTrustManagers(),null);
        javax.net.ssl.SSLSocketFactory previous=javax.net.ssl.HttpsURLConnection.getDefaultSSLSocketFactory();
        javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(tls.getSocketFactory());
        try {
            String product="pro".equals(kind)?"calendarmods":"clockmods";
            org.json.JSONArray shelf=StudioFiles.shelf(endpoint,product);
            if(shelf.length()<2)throw new AssertionError("Expected two store fonts");
            StudioFiles.importFont(activity,endpoint,shelf.getJSONObject(0));
            ThemeFeed feed=ThemeFeed.fetch(endpoint,product,null);
            if(ThemeFeed.fetch(endpoint,product,feed)!=feed)throw new AssertionError("Expected 304");
            String prefix="clock".equals(kind)?"remote.clock.studio.":"remote.calendar.studio.";
            ThemeFeed.Item item=feed.items.values().stream().filter(x->x.listed && x.id.startsWith(prefix)
                    && x.details.optInt("fonts")==2).max(java.util.Comparator.comparingInt(x->x.version)).orElseThrow(AssertionError::new);
            if(!item.details.getString("description").contains(kind) || item.details.getInt("bytes")<1000)
                throw new AssertionError("Missing release details");
            String id=item.id;
            int version=item.version;
            installTest(activity,item,endpoint);
            runOnMainSync(()->{
                StudioSurface preview=new StudioSurface(activity,id,version);
                org.mods.themes.ThemeDetails.show(activity,preview,id,item.manifest.optString("title"),
                        item.manifest.optString("author"),version,item.details,false,2);
                web=browser(preview);
            });
            waitFor("document.body?.dataset.ready==='true'");
            waitFor("document.querySelector('#screen').width>100");
            waitForIdleSync();
            SystemClock.sleep(300);
            if ("update".equals(phase) || "detail".equals(phase) || "rich".equals(phase)) capture(activity,"detail");
            sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            if (!StudioFiles.installed(activity,id,version))throw new AssertionError("Missing package");
            String zh=shelf.getJSONObject(0).getString("sha256"),other=shelf.getJSONObject(1).getString("sha256");
            if(!StudioFiles.faces(activity).keySet().containsAll(java.util.Arrays.asList(zh,other)))
                throw new AssertionError("Not all fonts were imported");
            if("update".equals(phase)) {
                if(version<2 || !zh.equals(StudioFiles.choice(activity,id,true))
                        || !other.equals(StudioFiles.choice(activity,id,false)))
                    throw new AssertionError("Lost custom choices on update");
                loadTheme(activity,id,version,true);
            }
            StudioFiles.reset(activity,id);
            loadTheme(activity,id,version,false);
            org.json.JSONObject rules=new org.json.JSONObject();
            for(String role:StudioFiles.ROLES){
                rules.put(role,new org.json.JSONObject().put("motion","slide_up").put("scale",1.25).put("font",other));
            }
            StudioFiles.saveRules(activity,id,rules);
            loadTheme(activity,id,version,false);
            waitFor("[...document.fonts].filter(f=>f.status==='loaded'&&f.family.startsWith('Role')).length===3");
            if(StudioFiles.custom(activity,id))throw new AssertionError("Role changes reset author fonts");
            if ("rich".equals(phase)) {
                if(version<3)throw new AssertionError("Requires a rich-text release");
                waitFor("document.querySelector('#screen').dataset.textMoving==='1'");
                capture(activity,"roles");
            }
            StudioFiles.override(activity,id,zh,other);
            loadTheme(activity,id,version,true);
            StudioFiles.prepare(activity,endpoint,item,kind,java.util.Collections.emptyMap());
            if(!other.equals(StudioFiles.choice(activity,id,false)))throw new AssertionError("Lost font preference");
            resetTest(activity,item);
            if(StudioFiles.custom(activity,id)||StudioFiles.rules(activity,id).length()!=0)throw new AssertionError("Restore failed");
            loadTheme(activity,id,version,false);
            Bundle status=new Bundle();
            if("seed".equals(phase)){
                StudioFiles.override(activity,id,zh,other);
                if(!StudioFiles.preferences(activity).edit().commit())throw new AssertionError("Preference write failed");
            }
            status.putString("stream","STORE PASS "+kind+" v"+version+" "+id+" fonts=2 bytes="+item.details.getInt("bytes")+"\n");
            sendStatus(2,status);
            SystemClock.sleep(1900);
        } finally {
            javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(previous);
        }
    }

    private void capture(StudioPreviewActivity activity,String name) throws Exception {
        android.graphics.Bitmap screenshot=getUiAutomation().takeScreenshot();
        if(screenshot==null)throw new AssertionError("No screenshot");
        try(java.io.OutputStream out=activity.openFileOutput(name+"-"+kind+".png",0)){
            screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);
        } finally {screenshot.recycle();}
    }

    private void loadTheme(StudioPreviewActivity activity,String id,int version,boolean custom) throws Exception {
        runOnMainSync(()->{
            if(mounted!=null){
                ((ViewGroup)mounted.getParent()).removeView(mounted);
                mounted.release();
            }
            StudioSurface view=new StudioSurface(activity,id,version);
            mounted=view;
            ((ViewGroup)activity.getWindow().getDecorView()).addView(view,new ViewGroup.LayoutParams(-1,-1));
            web=browser(view);
        });
        waitFor("document.body?.dataset.ready==='true'");
        waitFor("[...document.fonts].filter(f=>f.status==='loaded' && f.family.startsWith('asset')).length===2");
        if(custom)waitFor("[...document.fonts].filter(f=>f.status==='loaded' && f.family==='StudioOverride').length===2");
        else waitFor("![...document.fonts].some(f=>f.family==='StudioOverride')");
        waitFor("document.querySelector('#screen').width>100");
    }

    private void installTest(StudioPreviewActivity activity,ThemeFeed.Item item,String endpoint){
        com.calendarmods.StudioStoreCheck.install(activity,item,endpoint);
    }
    private void resetTest(StudioPreviewActivity activity,ThemeFeed.Item item){
        com.calendarmods.StudioStoreCheck.reset(activity,item);
    }

    /** Optional online smoke test. Hide Android network metadata without changing the device. */
    private void checkNetworkFallback(StudioPreviewActivity activity) throws Exception {
        android.content.Context restricted = new android.content.ContextWrapper(activity) {
            @Override public Object getSystemService(String name) {
                if (CONNECTIVITY_SERVICE.equals(name)) throw new SecurityException("No network metadata");
                return super.getSystemService(name);
            }
        };
        long end = SystemClock.elapsedRealtime() + 24000;
        do {
            String state = new String(StudioDeviceStatus.snapshot(restricted, true),
                    java.nio.charset.StandardCharsets.UTF_8);
            if ("other".equals(new org.json.JSONObject(state).getString("network"))) return;
            SystemClock.sleep(500);
        } while (SystemClock.elapsedRealtime() < end);
        throw new AssertionError("No successful HTTPS connectivity check");
    }

    private void checkInstalledStatus(StudioPreviewActivity activity, boolean textOnly) throws Exception {
        String id = "remote.status." + java.util.UUID.randomUUID();
        java.io.File directory = StudioFiles.folder(activity);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new AssertionError("Status fixture directory");
        java.io.File header = StudioFiles.header(activity, id, 1);
        org.json.JSONObject doc = new org.json.JSONObject()
                .put("schema", 1).put("width", 240).put("height", 120).put("dpi", 160)
                .put("background", "#000000").put("accent", "#ffffff")
                .put("locale", "en-US").put("mode", "fit");
        org.json.JSONArray layers = new org.json.JSONArray();
        if (textOnly) {
            // No status icon. The field itself must trigger the device refresh.
            layers.put(new org.json.JSONObject().put("kind", "field").put("id", "reading")
                    .put("format", "{电量百分比} · {网络状态}").put("size", 22).put("overflow", "shrink")
                    .put("x", 0).put("y", 0).put("w", 240).put("h", 120).put("fill", "#ffffff"));
        } else {
            for (String indicator : new String[]{"battery", "network"}) {
                layers.put(new org.json.JSONObject().put("kind", "status").put("indicator", indicator)
                        .put("id", indicator).put("x", layers.length() * 120).put("y", 0)
                        .put("w", 120).put("h", 120).put("iconSet", "lucide").put("fill", "#ffffff"));
            }
        }
        doc.put("layers", layers);
        String meta = new org.json.JSONObject().put("doc", doc).put("kind", kind)
                .put("resources", new org.json.JSONObject()).toString();
        WebView previous = web;
        try {
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(header)) {
                out.write(meta.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            runOnMainSync(() -> {
                mounted = new StudioSurface(activity, id, 1);
                activity.addContentView(mounted, new ViewGroup.LayoutParams(480, 240));
                web = browser(mounted);
            });
            waitFor("document.body?.dataset.ready==='true'");
            // Compare the installed surface with a fresh device snapshot, including
            // fallback on unavailable devices. Require a second automatic refresh.
            waitFor("performance.getEntriesByType('resource').filter(e=>e.name.endsWith('/status.json')).length>=2");
            if (textOnly) {
                // Read the real draw calls. The installed view can override font metrics.
                evaluate("(async()=>{const {statusFields}=await import(new URL('./status.js',document.baseURI).href);"
                        + "const state=await (await fetch('./status.json')).json(),fields=statusFields('en-US',state);"
                        + "const expected=fields['电量百分比']+' · '+fields['网络状态'];"
                        + "const ctx=document.querySelector('#screen').getContext('2d'),write=ctx.fillText;"
                        + "ctx.fillText=function(text,...args){write.call(this,text,...args);"
                        + "window.statusTest=text===expected?'pass':JSON.stringify({text,expected,state});ctx.fillText=write}"
                        + "})().catch(e=>window.statusTest=String(e))");
            } else {
                evaluate("(async()=>{const {draw}=await import(new URL('./render.js',document.baseURI).href);"
                        + "const state=await (await fetch('./status.json')).json();"
                        + "const actual=document.querySelector('#screen'), expected=document.createElement('canvas');"
                        + "expected.width=actual.width;expected.height=actual.height;"
                        + "draw(expected.getContext('2d')," + doc + ",{width:actual.width,height:actual.height,"
                        + "dpi:160*devicePixelRatio},new Date(),new Map(),false,state);"
                        + "const pixels=c=>c.getContext('2d').getImageData(0,0,c.width,c.height).data;"
                        + "const a=pixels(actual),b=pixels(expected);let ink=0,diff=0;"
                        + "for(let i=0;i<a.length;i+=4){ink+=b[i];diff+=Math.abs(a[i]-b[i])}"
                        + "window.statusTest=ink>0&&diff/ink<0.03?'pass':JSON.stringify({ink,diff,state})"
                        + "})().catch(e=>window.statusTest=String(e))");
            }
            waitFor("window.statusTest");
            if (!"true".equals(evaluate("window.statusTest==='pass'")))
                throw new AssertionError(evaluate("window.statusTest"));
        } finally {
            runOnMainSync(() -> {
                if (mounted != null) {
                    ((ViewGroup) mounted.getParent()).removeView(mounted);
                    mounted.release();
                    mounted = null;
                }
                web = previous;
            });
            if (!header.delete() && header.exists()) throw new AssertionError("Status fixture cleanup");
        }
    }

    private void checkThumbnails(StudioPreviewActivity activity) throws Exception {
        org.json.JSONObject images=new org.json.JSONObject();
        for(String key:new String[]{"portrait","landscape"}){
            boolean wide="landscape".equals(key);
            android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(wide?48:24,wide?24:48,
                    android.graphics.Bitmap.Config.ARGB_8888);
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            b.compress(android.graphics.Bitmap.CompressFormat.JPEG,85,out);
            images.put(key,android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP));
        }
        org.json.JSONObject design=new org.json.JSONObject().put("previews",images);
        String hash=ThemeFeed.sha256(design.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StudioThumbnail.cache(activity,design,hash);
        org.json.JSONObject details=new org.json.JSONObject().put("design",hash);
        for(boolean wide:new boolean[]{false,true}){
            android.content.res.Configuration config=new android.content.res.Configuration();
            config.orientation=wide?android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    :android.content.res.Configuration.ORIENTATION_PORTRAIT;
            StudioThumbnail[] view=new StudioThumbnail[1];
            runOnMainSync(()->{
                view[0]=new StudioThumbnail(activity.createConfigurationContext(config),"example",1,details);
                activity.addContentView(view[0],new ViewGroup.LayoutParams(64,64));
            });
            boolean[] matched={false};
            for(int i=0;i<100 && !matched[0];i++){
                SystemClock.sleep(50);
                runOnMainSync(()->{
                    android.graphics.drawable.Drawable art=((android.widget.ImageView)view[0].getChildAt(0)).getDrawable();
                    matched[0]=art!=null && wide==(art.getIntrinsicWidth()>art.getIntrinsicHeight());
                });
            }
            runOnMainSync(()->((ViewGroup)view[0].getParent()).removeView(view[0]));
            if(!matched[0])throw new AssertionError("Wrong store preview, landscape="+wide);
        }
    }

    // Opt in with -e checkWeather true on an isolated, credentialed APK.
    private void checkLiveWeather(StudioPreviewActivity activity) throws Exception {
        if (!activity.getPackageName().startsWith("org.mods.accept.")) throw new AssertionError("Use an isolated package");
        android.content.SharedPreferences prefs=activity.getSharedPreferences("studio_weather",0);
        String original=prefs.getString("city",null);
        try {
            evaluate("(async()=>{let stage='city lookup';try{"
                    +"const read=async url=>{const r=await fetch(url,{cache:'no-store'});if(!r.ok)throw Error();return r.json()};"
                    +"const cities=await read('./cities.json?q=101010100&lang=zh-CN');"
                    +"if(!cities.choices.some(c=>c.id==='101010100'))throw Error();"
                    +"stage='city pick';await read('./cities.json?pick=101010100');"
                    +"stage='weather';const data=await read('./weather.json?lang=zh-CN&parts=current,daily,hourly');"
                    +"stage='current';if(!data.city||!data.current?.condition?.code)throw Error();"
                    +"stage='daily';if(data.daily?.days?.length!==7)throw Error();"
                    +"stage='hourly';if(data.hourly?.hours?.length!==24)throw Error();"
                    +"stage='fields';const api=await import(new URL('./weather.js',document.baseURI).href);"
                    +"for(const field of ['实况.温度','逐日7.最高温','逐时24.温度'])"
                    +"if(!/\\d/.test(api.weatherText(field,data,'zh-CN')))throw Error();"
                    +"stage='icons';for(const [weatherSource,forecastIndex] of [['current',1],['daytime',7],['nighttime',7],['hourly',24]]){"
                    +"const c=document.createElement('canvas').getContext('2d');"
                    +"api.weatherIcon(c,{w:48,h:48,weatherSource,forecastIndex},data);"
                    +"if(!c.getImageData(0,0,48,48).data.some(Boolean))throw Error()}"
                    +"window.weatherResult='pass'}catch{window.weatherResult=stage}})()");
            waitFor("window.weatherResult");
            if (!"true".equals(evaluate("window.weatherResult==='pass'")))
                throw new AssertionError("Live weather failed at "+evaluate("window.weatherResult"));
        } finally {
            prefs.edit().putString("city",original).apply();
        }
    }

    @android.annotation.TargetApi(29)
    private void chooseSetting(ViewGroup panel, String key, Object choice, int button) {
        runOnMainSync(() -> panel.findViewWithTag("studio-setting-"+key).performClick());
        waitForIdleSync();
        runOnMainSync(() -> {
            for (View root : android.view.inspector.WindowInspector.getGlobalWindowViews()) {
                android.widget.EditText input = root.findViewWithTag("studio-setting-input");
                android.widget.Spinner spinner = root.findViewWithTag("studio-setting-choice");
                if (input == null && spinner == null) continue;
                if (choice instanceof Integer) spinner.setSelection((Integer)choice);
                if (choice instanceof String) input.setText((String)choice);
                if (!root.findViewById(button).performClick()) throw new AssertionError("Cannot choose setting "+key);
                return;
            }
            throw new AssertionError("Cannot find setting "+key);
        });
        waitForIdleSync();
    }

    @android.annotation.TargetApi(29)
    private void checkSettingDialogs(StudioPreviewActivity activity, String id) throws Exception {
        final ViewGroup[] attached = new ViewGroup[1];
        java.util.concurrent.atomic.AtomicInteger updates = new java.util.concurrent.atomic.AtomicInteger();
        runOnMainSync(() -> {
            attached[0] = StudioStyles.panel(activity,id,1,updates::incrementAndGet);
            activity.addContentView(attached[0],new ViewGroup.LayoutParams(-1,-2));
        });
        ViewGroup panel = attached[0];
        try {
            chooseSetting(panel,"ink","#012345",android.R.id.button2);
            if (updates.get()!=0 || new org.json.JSONObject(StudioStyles.values(activity,id,1)).has("ink"))
                throw new AssertionError("Cancel changed color");
            chooseSetting(panel,"ink","#314159",android.R.id.button1);
            chooseSetting(panel,"format","yyyy / MM",android.R.id.button1);
            chooseSetting(panel,"size","21",android.R.id.button1);
            chooseSetting(panel,"arrows",1,android.R.id.button1);
            chooseSetting(panel,"weekStart",2,android.R.id.button1);
            chooseSetting(panel,"blink",0,android.R.id.button1);
            chooseSetting(panel,"rate",1,android.R.id.button1);
            org.json.JSONObject saved = new org.json.JSONObject(StudioStyles.values(activity,id,1));
            if (updates.get()!=7 || !saved.getBoolean("blink") || !"one_second".equals(saved.getString("rate"))
                    || !"#314159".equals(saved.getString("ink")) || saved.getBoolean("arrows")
                    || !"yyyy / MM".equals(saved.getString("format")) || saved.getInt("size")!=21
                    || saved.getInt("weekStart")!=6) throw new AssertionError("Settings panel "+saved);
            chooseSetting(panel,"ink",null,android.R.id.button3);
            chooseSetting(panel,"arrows",0,android.R.id.button1);
            saved = new org.json.JSONObject(StudioStyles.values(activity,id,1));
            if (updates.get()!=9 || saved.has("ink") || !saved.getBoolean("arrows"))
                throw new AssertionError("Reset lost other settings");
        } finally {
            runOnMainSync(() -> ((ViewGroup)panel.getParent()).removeView(panel));
        }
    }

    private void checkPlanner(StudioPreviewActivity activity) throws Exception {
        if (!getTargetContext().getPackageName().startsWith("org.mods.accept.studio")) return;
        String id = "remote.planner." + java.util.UUID.randomUUID();
        String day = "2032-02-29";
        java.time.LocalDate date = StudioAgenda.day(day);
        if (StudioScheduleStore.manual(activity,date).length() != 0)
            throw new AssertionError("Use a clean audit app for the leap-day fixture");
        java.io.File header = StudioFiles.header(activity,id,1);
        WebView previous = web;
        try {
            org.json.JSONObject month = new org.json.JSONObject()
                    .put("id","month").put("kind","month").put("x",10).put("y",15).put("w",340).put("h",300)
                    .put("dateGroup","planner").put("showTitle",true).put("titleFormat","yyyy年M月").put("swipe",true)
                    .put("showJump",true).put("showArrows",false).put("fill","#f0f0ff")
                    .put("bindings",new org.json.JSONObject().put("showArrows",new org.json.JSONObject()
                            .put("id","arrows").put("label","Month arrows")).put("fill",new org.json.JSONObject()
                            .put("id","ink").put("label","Ink"))
                            .put("titleFormat",new org.json.JSONObject().put("id","format").put("label","Format"))
                            .put("titleSize",new org.json.JSONObject().put("id","size").put("label","Title size"))
                            .put("weekStart",new org.json.JSONObject().put("id","weekStart").put("label","First day")));
            org.json.JSONObject agenda = new org.json.JSONObject()
                    .put("id","events").put("kind","agenda").put("dateGroup","planner")
                    .put("x",10).put("y",330).put("w",340).put("h",130).put("fill","#f0f0ff");
            org.json.JSONObject add = new org.json.JSONObject()
                    .put("id","add").put("kind","control").put("control","filled").put("text","Add")
                    .put("action","addEvent").put("dateGroup","planner")
                    .put("x",25).put("y",480).put("w",140).put("h",48);
            org.json.JSONObject clock = new org.json.JSONObject()
                    .put("id","clock").put("kind","field").put("format","HH:mm:ss")
                    .put("x",20).put("y",534).put("w",320).put("h",60).put("size",36)
                    .put("fill","#ffffff").put("blinkColon",false).put("colonBlinkRate","half_second")
                    .put("bindings",new org.json.JSONObject()
                            .put("blinkColon",new org.json.JSONObject().put("id","blink").put("label","Blink"))
                            .put("colonBlinkRate",new org.json.JSONObject().put("id","rate").put("label","Blink rate")))
                    .put("runs",new org.json.JSONArray()
                            .put(new org.json.JSONObject().put("from",2).put("to",3).put("fill","#ff0000"))
                            .put(new org.json.JSONObject().put("from",5).put("to",6).put("fill","#ff0000").put("size",23)));
            org.json.JSONObject doc = new org.json.JSONObject().put("schema",1).put("locale","zh-CN")
                    .put("width",360).put("height",600).put("dpi",160).put("mode","fit")
                    .put("background","#182533").put("accent","#b29af0")
                    .put("layers",new org.json.JSONArray().put(month).put(agenda).put(add).put(clock));
            String meta = new org.json.JSONObject().put("kind",kind).put("doc",doc)
                    .put("resources",new org.json.JSONObject()).toString();
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(header)) {
                out.write(meta.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            if (StudioStyles.save(activity,id,1,"ink","red") || StudioStyles.save(activity,id,1,"arrows",1)
                    || !StudioStyles.save(activity,id,1,"ink","#112233") || !StudioStyles.save(activity,id,1,"arrows",true)
                    || !"{}".equals(StudioStyles.values(activity,"remote.other",1)))
                throw new AssertionError("Invalid style override or cross-theme leak");
            if (!StudioStyles.save(activity,id,1,"ink",null)
                    || new org.json.JSONObject(StudioStyles.values(activity,id,1)).has("ink"))
                throw new AssertionError("Single setting reset");
            for (String bad : new String[]{"file:///tmp/x","javascript:alert(1)","https://user@example.org/","intent://host"}) {
                try {
                    StudioPreviewActivity.browserIntent(bad);
                    throw new AssertionError("Unexpected external scheme");
                } catch (IllegalArgumentException expected) {}
            }
            Intent external = StudioPreviewActivity.browserIntent("https://example.org/news?q=1");
            if (!Intent.ACTION_VIEW.equals(external.getAction()) || !external.hasCategory(Intent.CATEGORY_BROWSABLE))
                throw new AssertionError("Invalid browser intent");
            if (android.os.Build.VERSION.SDK_INT >= 29) checkSettingDialogs(activity,id);
            runOnMainSync(() -> {
                ViewGroup panel = StudioStyles.panel(activity,id,1,() -> {});
                if (panel.getChildCount()!=8 || panel.findViewWithTag("studio-setting-arrows")==null
                        || panel.findViewWithTag("studio-setting-rate")==null)
                    throw new AssertionError("Installed style panel missing properties");
                mounted = new StudioSurface(activity,id,1);
                activity.addContentView(mounted,new ViewGroup.LayoutParams(720,1200));
                web = browser(mounted);
            });
            waitFor("document.body.dataset.ready && document.querySelector('[data-calendar=next]')");
            waitFor("performance.getEntriesByType('resource').some(e=>e.name.includes('interaction.json?'))");
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                // The two red separators are the only red ink in the installed
                // theme. Check the actual WebView canvas on consecutive seconds.
                evaluate("window.checkBlink=()=>{const c=document.querySelector('#screen'),next=+c.dataset.nextBlink;"
                        +"if(!next||next%1000)return false;"
                        +"const pixels=c.getContext('2d').getImageData(0,0,c.width,c.height).data;"
                        +"let red=0;for(let i=0;i<pixels.length;i+=4)"
                        +"if(pixels[i]>180&&pixels[i+1]<70&&pixels[i+2]<70)red++;"
                        +"const lit=next%2000===1000;"
                        +"if(lit?red===0:red!==0)throw Error('Wrong ink '+red+' at '+next);"
                        +"window.firstBlink??=next;return next>window.firstBlink}");
                waitFor("window.checkBlink()");
            }
            // A real Android touch stream must reach the calendar region and
            // update both the date picker and the linked event form.
            evaluate("document.querySelector('[data-calendar=jump]').click()");
            waitFor("document.querySelector('md-dialog input[type=date]')");
            evaluate("document.querySelector('md-dialog input').value='2032-01-31';document.querySelector('md-dialog md-filled-button').click()");
            waitFor("!document.querySelector('md-dialog')");
            SystemClock.sleep(400);
            long start = SystemClock.uptimeMillis();
            for (int step=0; step<=8; step++) {
                final int index = step;
                runOnMainSync(() -> {
                    int action = index==0 ? android.view.MotionEvent.ACTION_DOWN : index==8 ?
                            android.view.MotionEvent.ACTION_UP : android.view.MotionEvent.ACTION_MOVE;
                    android.view.MotionEvent event = android.view.MotionEvent.obtain(start, SystemClock.uptimeMillis(),
                            action, mounted.getWidth()*(.8f-.075f*index), mounted.getHeight()*.3f, 0);
                    boolean handled = mounted.dispatchTouchEvent(event);
                    event.recycle();
                    if (index==0 && !handled) throw new AssertionError("Calendar drag was not routed");
                });
                SystemClock.sleep(28);
            }
            waitFor("document.querySelector('[data-kind=month]').getAttribute('aria-busy')==='false'");
            evaluate("document.querySelector('[data-control=add] md-filled-button').click()");
            waitFor("document.querySelector('md-dialog input[type=date]')?.value==='2032-02-29'");
            waitFor("getComputedStyle(document.querySelector('md-dialog input[type=text]')).opacity==='1'");
            evaluate("document.querySelector('md-dialog input[type=text]').value='Studio 约会 & 100%';document.querySelector('md-dialog md-filled-button').click()");
            waitFor("!document.querySelector('md-dialog')");
            org.json.JSONArray saved = StudioScheduleStore.manual(activity,date);
            if (saved.length()!=1 || !"Studio 约会 & 100%".equals(saved.getJSONObject(0).getString("title")))
                throw new AssertionError("Local agenda was not persisted");
            String rowId=saved.getJSONObject(0).getString("id");
            evaluate("(async()=>{try{const api=await import(new URL('./player-ui.js',document.baseURI).href);"
                    +"const day='2032-02-29', load=async()=>await (await fetch('./agenda.json?day='+day,{cache:'no-store'})).json();"
                    +"const id=(await load()).items.find(i=>i.title==='Studio 约会 & 100%').id;"
                    +"const edited=await api.localEdit('agenda',{day,id,op:'save',title:'Updated',hour:9,minute:15});"
                    +"if(!edited.items.some(i=>i.id===id&&i.hour===9&&i.minute===15&&i.title==='Updated'))throw Error('edit');"
                    +"const removed=await api.localEdit('agenda',{day,id,op:'delete'});"
                    +"if(removed.items.some(i=>i.id===id))throw Error('remove');"
                    +"window.agendaResult='pass'}catch(e){window.agendaResult=String(e)}})()");
            waitFor("window.agendaResult");
            if (!"true".equals(evaluate("window.agendaResult==='pass'"))
                    || StudioScheduleStore.manual(activity,date).length()!=0)
                throw new AssertionError("Local agenda update: "+evaluate("window.agendaResult"));
            if (!"missing".equals(StudioAgenda.edit(activity,new org.json.JSONObject().put("day",day)
                    .put("id",rowId).put("op","delete")).optString("error")))
                throw new AssertionError("Stale event id");
            StudioFiles.reset(activity,id);
            if (!"{}".equals(StudioStyles.values(activity,id,1))) throw new AssertionError("Theme reset");
        } finally {
            runOnMainSync(() -> {
                if (mounted!=null) {
                    ((ViewGroup)mounted.getParent()).removeView(mounted);
                    mounted.release(); mounted=null;
                }
                web=previous;
            });
            StudioFiles.preferences(activity).edit().remove("options."+id+".1").remove("style."+id).apply();
            org.json.JSONArray rows = StudioScheduleStore.manual(activity,date);
            for (int i=0; i<rows.length(); i++) {
                org.json.JSONObject row=rows.getJSONObject(i);
                if ("Studio 约会 & 100%".equals(row.optString("title")) || "Updated".equals(row.optString("title")))
                    StudioScheduleStore.remove(activity,date,row.getString("id"));
            }
            if (!header.delete() && header.exists()) throw new AssertionError("Fixture cleanup");
        }
    }

    private void checkInteractions(StudioPreviewActivity activity) throws Exception {
        String id="remote.actions."+java.util.UUID.randomUUID();
        java.io.File header=StudioFiles.header(activity,id,1);
        WebView previous=web;
        try {
            org.json.JSONObject base=new org.json.JSONObject()
                    .put("width",240).put("height",120).put("dpi",160).put("mode","fit")
                    .put("background","#162832").put("accent","#bca5ff");
            org.json.JSONObject button=new org.json.JSONObject().put("kind","control").put("id","go")
                    .put("control","filled").put("text","Open").put("action","open").put("target","next")
                    .put("x",54).put("y",36).put("w",132).put("h",48);
            org.json.JSONObject next=new org.json.JSONObject(base.toString()).put("name","Forecast").put("id","next")
                    .put("layers",new org.json.JSONArray().put(new org.json.JSONObject(button.toString())
                            .put("action","dialog").put("message","OK?").put("target","home")));
            base.put("schema",1).put("locale","en-US").put("layers",new org.json.JSONArray().put(button))
                    .put("pages",new org.json.JSONArray().put(next));
            String meta=new org.json.JSONObject().put("kind",kind).put("doc",base)
                    .put("resources",new org.json.JSONObject()).toString();
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(header)){
                out.write(meta.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            runOnMainSync(()->{
                mounted=new StudioSurface(activity,id,1);
                activity.addContentView(mounted,new ViewGroup.LayoutParams(720,360));
                web=browser(mounted);
            });
            waitFor("document.body.dataset.ready && document.querySelector('[data-page=home] md-filled-button')");
            waitFor("performance.getEntriesByType('resource').some(e=>e.name.includes('interaction.json?'))");
            SystemClock.sleep(350);
            boolean[] accepted=new boolean[2];
            runOnMainSync(()->{
                for(int i=0;i<2;i++){
                    long time=SystemClock.uptimeMillis();
                    float x=i==0?3:mounted.getWidth()/2f, y=mounted.getHeight()/2f;
                    android.view.MotionEvent e=android.view.MotionEvent.obtain(time,time,0,x,y,0);
                    accepted[i]=mounted.dispatchTouchEvent(e);
                    e.setAction(android.view.MotionEvent.ACTION_UP);
                    mounted.dispatchTouchEvent(e);
                    e.recycle();
                }
            });
            if(accepted[0]||!accepted[1])throw new AssertionError("Wrong touch routing");
            waitFor("document.querySelector('[data-page=next]')");
            SystemClock.sleep(500);
            runOnMainSync(()->{
                androidx.activity.OnBackPressedDispatcher dispatcher=activity.getOnBackPressedDispatcher();
                dispatcher.dispatchOnBackStarted(new androidx.activity.BackEventCompat(0f,120f,0f,0));
                dispatcher.dispatchOnBackProgressed(new androidx.activity.BackEventCompat(130f,120f,.6f,0));
            });
            waitFor("document.querySelector('#screen').style.transform.includes('scale')");
            runOnMainSync(()->activity.getOnBackPressedDispatcher().dispatchOnBackCancelled());
            waitFor("!document.querySelector('#screen').style.transform && document.querySelector('[data-page=next]')");
            runOnMainSync(()->{
                long time=SystemClock.uptimeMillis();
                android.view.MotionEvent tap=android.view.MotionEvent.obtain(time,time,0,
                        mounted.getWidth()*.27f,mounted.getHeight()/2f,0);
                mounted.dispatchTouchEvent(tap);
                tap.setAction(android.view.MotionEvent.ACTION_UP);
                mounted.dispatchTouchEvent(tap);
                tap.recycle();
            });
            waitFor("document.querySelector('md-dialog')?.open");
            SystemClock.sleep(400);
            runOnMainSync(()->{
                androidx.activity.OnBackPressedDispatcher dispatcher=activity.getOnBackPressedDispatcher();
                dispatcher.dispatchOnBackStarted(new androidx.activity.BackEventCompat(720f,120f,0f,1));
                dispatcher.dispatchOnBackProgressed(new androidx.activity.BackEventCompat(600f,120f,.5f,1));
            });
            waitFor("document.querySelector('md-dialog')?.shadowRoot.querySelector('dialog').style.scale");
            runOnMainSync(()->activity.getOnBackPressedDispatcher().onBackPressed());
            waitFor("!document.querySelector('md-dialog') && document.querySelector('[data-page=next]')");
            runOnMainSync(()->activity.getOnBackPressedDispatcher().onBackPressed());
            waitFor("document.querySelector('[data-page=home]')");
        } finally {
            runOnMainSync(()->{
                if(mounted!=null){
                    ((ViewGroup)mounted.getParent()).removeView(mounted);
                    mounted.release(); mounted=null;
                }
                web=previous;
            });
            if(!header.delete() && header.exists())throw new AssertionError("Fixture cleanup");
        }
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
            evaluate("fetch('./status.json',{cache:'no-store'}).then(r=>r.json()).then(s=>window.testStatus=s)");
            waitFor("Number.isInteger(window.testStatus?.battery) && typeof window.testStatus.charging==='boolean' "
                    + "&& ['unknown','offline','ethernet','weak','fair','wifi','mobile','other'].includes(window.testStatus.network)");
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
            checkThumbnails(activity);
            checkInstalledStatus(activity, false);
            checkInstalledStatus(activity, true);
            checkInteractions(activity);
            checkPlanner(activity);
            if (checkWeather) checkLiveWeather(activity);
            if (checkInternet) checkNetworkFallback(activity);
            if (endpoint!=null) exerciseStore(activity,endpoint,cert);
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
            if(mounted!=null)runOnMainSync(mounted::release);
            if(activity!=null)runOnMainSync(activity::finish);
            finish(result.getString("stream","").startsWith("PASS")?-1:0,result);
        }
    }
}
