package org.mods.themes;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Each version becomes visible only after all referenced objects have passed verification. */
public final class StudioFiles {
    private StudioFiles() {}
    private static final int MIB = 1024 * 1024;
    private static final String HASH = "[0-9a-f]{64}";
    private static final String FONT = "font/";
    static File folder(Context context) {
        return new File(context.getFilesDir(), "studio-v2");
    }
    public static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("studio-preferences", Context.MODE_PRIVATE);
    }
    static File asset(Context context, String digest) {
        check(digest.matches(HASH));
        return new File(folder(context), digest);
    }
    static void check(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid Studio content");
    }
    private static void replace(File target, byte[] data) throws IOException {
        AtomicFile file = new AtomicFile(target);
        FileOutputStream output = file.startWrite();
        try {
            output.write(data);
            file.finishWrite(output);
        } catch (IOException e) { file.failWrite(output); throw e; }
    }
    private static void verifyFont(byte[] data) throws IOException {
        if (data.length < 12 || data.length > 16*MIB ||
                (ByteBuffer.wrap(data).getInt() != 0x4F54544F && ByteBuffer.wrap(data).getInt() != 0x00010000))
            throw new IOException("Invalid typeface");
    }
    private static void store(Context context, String origin, String hash, int size,
                              String font, Map<String, byte[]> supplied) throws IOException {
        File file = asset(context, hash);
        if (file.length() == size) {
            try (InputStream in = new FileInputStream(file)) {
                if (ThemeFeed.sha256(ThemeFeed.read(in, size, null)).equals(hash)) return;
            }
        }
        byte[] bytes = supplied.get(hash);
        if (bytes == null) bytes = ThemeFeed.asset(origin, hash, size, null);
        check(bytes.length == size && hash.equals(ThemeFeed.sha256(bytes)));
        if (font != null) verifyFont(bytes);
        replace(file, bytes);
        if (font != null && new Typeface.Builder(file).build() == null) {
            if (!file.delete()) file.deleteOnExit();
            throw new IOException("Cannot load font");
        }
    }

    static File header(Context context, String id, int version) {
        check(id.matches("[a-z][a-z0-9.-]{1,119}") && version > 0);
        return new File(folder(context), id + "." + version + ".json");
    }
    public static boolean installed(Context context, String id, int version) {
        return id.startsWith("remote.") && header(context,id,version).isFile();
    }
    public static synchronized void prepare(Context context, String origin, ThemeFeed.Item item,
                               String kind, Map<String, byte[]> existing) throws IOException, JSONException {
        String digest = item.details.optString("design");
        if (digest.isEmpty()) return;
        check(item.listed && digest.matches(HASH) && !origin.isEmpty());
        byte[] bytes = ThemeFeed.get(origin,"/v1/designs/"+item.id+"/"+item.version,MIB,null,null);
        check(digest.equals(ThemeFeed.sha256(bytes)));
        JSONObject doc = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        JSONObject resources = doc.getJSONObject("resources");
        doc.remove("resources");
        JSONArray layers = doc.getJSONArray("layers");
        check(doc.getInt("schema")==1 && layers.length()<=160 && resources.length()<=80);
        Map<String, byte[]> supplied = new HashMap<>();
        for (byte[] value : existing.values()) supplied.put(ThemeFeed.sha256(value), value);
        TreeSet<String> needed = new TreeSet<>();
        JSONArray allLayers = new JSONArray();
        JSONArray pages = doc.has("pages") ? doc.getJSONArray("pages") : new JSONArray();
        check(pages.length()<=15);
        java.util.Set<String> ids = new java.util.HashSet<>();
        ids.add("home");
        for(int index=-1;index<pages.length();index++){
            JSONObject page=index<0?doc:pages.getJSONObject(index);
            if(index>=0)check(page.getString("id").matches("[a-zA-Z0-9_-]{1,48}") && ids.add(page.getString("id")));
            JSONArray primary=page.getJSONArray("layers");
            check(primary.length()<=160);
            for(int i=0;i<primary.length();i++) allLayers.put(primary.getJSONObject(i));
            if(page.has("landscape")){
                JSONObject wide=page.getJSONObject("landscape");
                JSONArray alternate=wide.getJSONArray("layers");
                check(alternate.length()<=160 && page.getInt("width")<page.getInt("height")
                        && wide.getInt("width")>wide.getInt("height"));
                for(int i=0;i<alternate.length();i++) allLayers.put(alternate.getJSONObject(i));
            }
        }
        for(int i=0;i<allLayers.length();i++) {
            JSONObject layer=allLayers.getJSONObject(i);
            if(layer.has("target"))check(ids.contains(layer.getString("target")));
            if(layer.has("runs")){
                JSONArray runs=layer.getJSONArray("runs");
                check(runs.length()<=256);
                int last=0;
                String source=layer.optString("field".equals(layer.getString("kind"))?"format":"text");
                for(int j=0;j<runs.length();j++){
                    JSONObject run=runs.getJSONObject(j);
                    int from=run.getInt("from"),to=run.getInt("to");
                    check(from>=last && from<to && to<=source.length());
                    last=to;
                    String font=run.optString("font");
                    if(font.matches(HASH)){
                        check(resources.getJSONObject(font).getString("mime").startsWith(FONT));
                        needed.add(font);
                    }
                }
            }
            for(String key : Arrays.asList("font","asset")){
                String hash=layer.optString(key);
                if("font".equals(key) && !hash.matches(HASH)) continue;
                if(!layer.has(key)) continue;
                String mime=resources.getJSONObject(hash).getString("mime");
                check(hash.matches(HASH) && mime.startsWith("font".equals(key)?FONT:layer.getString("kind")+"/"));
                needed.add(hash);
            }
        }
        check(needed.size()==resources.length());
        int total=0, fontBytes=0, count=0;
        SharedPreferences.Editor index=preferences(context).edit();
        for(String hash : needed){
            JSONObject entry=resources.getJSONObject(hash);
            String mime=entry.getString("mime");
            int size=(Integer)entry.get("size");
            boolean font=mime.matches("font/(ttf|otf)");
            int limit=font?16:mime.matches("video/(mp4|webm)")?24:mime.matches("image/(png|jpeg|webp)")?8:0;
            check(size>0 && size<=limit*MIB && (total+=size)<=80*MIB);
            String title=null;
            if(font){
                check(++count<=8 && (fontBytes+=size)<=32*MIB);
                title=entry.optString("title",item.manifest.getString("title")+" · "+count);
                check(title.length()<=160);
                index.putString("face."+hash,title);
            }
            store(context,origin,hash,size,title,supplied);
        }
        check(count==item.details.getInt("fonts"));
        String settings = StudioStyles.describe(context, doc);
        StudioThumbnail.cache(context,doc,digest);
        doc.remove("previews");
        JSONObject meta=new JSONObject().put("doc",doc).put("kind",kind).put("resources",resources);
        byte[] header=meta.toString().getBytes(StandardCharsets.UTF_8);
        check(header.length<=MIB);
        replace(header(context,item.id,item.version), header);
        index.putString("options."+item.id+"."+item.version,settings)
                .putString("info."+item.id+"."+item.version,item.details.toString()).apply();
    }

    // A newer revision can remove all weather layers. Previews have no installed theme id.
    static void recordWeatherRequest(Context context, String id, int version) {
        if (id == null || weatherRequested(context, id, version)) return;
        preferences(context).edit().putBoolean("weather." + id + "." + version, true).apply();
    }

    public static boolean weatherRequested(Context context, String id, int version) {
        return preferences(context).getBoolean("weather." + id + "." + version, false);
    }

    public static JSONObject info(Context context, String id, int version) {
        try { return new JSONObject(preferences(context).getString("info."+id+"."+version, "{}")); }
        catch (JSONException ignored) { return new JSONObject(); }
    }
    // Reconstruct a .mods stream without duplicating media or granting a file URI.
    static InputStream open(Context context, String id, int version) throws IOException, JSONException {
        byte[] bytes = new AtomicFile(header(context,id,version)).readFully();
        JSONObject meta = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        JSONObject resources = meta.getJSONObject("resources");
        TreeSet<String> keys = new TreeSet<>();
        for(Iterator<String> it=resources.keys();it.hasNext();)keys.add(it.next());
        Vector<InputStream> parts=new Vector<>();
        parts.add(new ByteArrayInputStream(ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                .put("MODS/1\r\n".getBytes(StandardCharsets.US_ASCII)).putInt(bytes.length).array()));
        parts.add(new ByteArrayInputStream(bytes));
        try {
            for(String key:keys)parts.add(new FileInputStream(asset(context,key)));
            return new SequenceInputStream(parts.elements());
        } catch(IOException | RuntimeException failure){
            for(InputStream in:parts)in.close();
            throw failure;
        }
    }

    public static JSONArray shelf(String origin, String product) throws IOException, JSONException {
        if(origin.isEmpty())return new JSONArray();
        JSONObject data=new JSONObject(new String(ThemeFeed.get(origin,"/v1/fonts",MIB,null,null),StandardCharsets.UTF_8));
        check(product.equals(data.getString("product")) && data.getInt("schemaVersion")==1);
        JSONArray items=data.getJSONArray("items");
        check(items.length()<=500);
        for(int i=0;i<items.length();i++){
            JSONObject item=items.getJSONObject(i);
            check(item.getBoolean("listed") && item.getString("sha256").matches(HASH)
                    && item.getString("title").length()<=160 && item.getString("author").length()<=160
                    && item.getString("license").length()<=480
                    && item.getInt("size")>0 && item.getInt("size")<=16*MIB);
        }
        return items;
    }
    public static synchronized void importFont(Context context, String origin, JSONObject item)
            throws IOException, JSONException {
        String hash=item.getString("sha256");
        store(context,origin,hash,item.getInt("size"),item.getString("title"),Collections.emptyMap());
        preferences(context).edit().putString("face."+hash,item.getString("title")).apply();
    }
    public static Map<String,String> faces(Context context) {
        Map<String,String> result=new LinkedHashMap<>();
        for(Map.Entry<String,?> e:preferences(context).getAll().entrySet()){
            if(e.getKey().startsWith("face.")){
                String hash=e.getKey().substring(5);
                if(hash.matches(HASH) && asset(context,hash).isFile())result.put(hash,(String)e.getValue());
            }
        }
        return result;
    }
    public static String choice(Context context, String id, boolean chinese){
        return preferences(context).getString((chinese?"zh.":"other.")+id,"");
    }
    static final String[] ROLES={"time","date","supporting"};
    static final String[] MOTIONS={"","none","fade","slide_up","slide_down","slide_right","scale","flip","scan"};
    public static JSONObject rules(Context c,String id){
        try {return new JSONObject(preferences(c).getString("text."+id,"{}"));}
        catch(JSONException bad){return new JSONObject();}
    }
    static void saveRules(Context c,String id,JSONObject rules){
        preferences(c).edit().putString("text."+id,rules.toString()).apply();
    }
    /** Only host settings are sent to the player, with file identities kept on the native side. */
    public static String typography(Context c,String id){
        JSONObject object=rules(c,id);
        try{

            for(String key:ROLES){
                JSONObject r=object.optJSONObject(key);
                if(r==null)r=new JSONObject();
                String font=r.optString("font");
                if(!font.isEmpty()&&font.matches(HASH)&&asset(c,font).isFile())r.put("font",true);
                else r.remove("font");

                object.put(key,r);
            }
            return object.toString();
        }catch(JSONException invalid){return "{}";}
    }
    public static boolean custom(Context context,String id){
        return preferences(context).contains("zh."+id);
    }
    public static void override(Context context,String id,String zh,String other){
        for(String key:Arrays.asList(zh,other))check(key.isEmpty()||asset(context,key).isFile());
        preferences(context).edit().putString("zh."+id,zh).putString("other."+id,other).apply();
    }
    public static void reset(Context context,String id){
        preferences(context).edit().remove("zh."+id).remove("other."+id).remove("text."+id).remove("style."+id).apply();
    }
    public static Typeface typeface(Context context,String hash){
        return hash.isEmpty()?Typeface.DEFAULT:new Typeface.Builder(asset(context,hash)).build();
    }
}
