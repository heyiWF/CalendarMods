package org.mods.themes;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.AtomicFile;
import android.util.Base64;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;
import org.json.JSONObject;
import com.calendarmods.BuildConfig;

/** Store artwork lives in the authenticated design, independent of media/font installation. */
public final class StudioThumbnail extends FrameLayout {
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static final int LIMIT = 1024 * 1024;
    private final String id, hash;
    private final int version;
    private final ImageView artwork;
    private volatile int generation;

    public StudioThumbnail(Context context) {
        this(context, "", 0, null);
    }

    public StudioThumbnail(Context context, String id, int version, JSONObject details) {
        super(context);
        this.id=id;
        this.version=version;
        hash=details==null?"":details.optString("design");
        artwork=new ImageView(context);
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(artwork,new LayoutParams(-1,-1));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static AtomicFile cached(Context c, String digest, String orientation) {
        return new AtomicFile(new File(c.getCacheDir(),"studio-"+digest+"-"+orientation+".jpg"));
    }

    static synchronized void cache(Context c, JSONObject design, String digest) {
        JSONObject previews=design.optJSONObject("previews");
        if(previews==null || !digest.matches("[a-f0-9]{64}"))return;
        for(String key:new String[]{"portrait","landscape"}){
            String data=previews.optString(key);
            if(data.isEmpty()||data.length()>200000)continue;
            AtomicFile file=cached(c,digest,key);
            FileOutputStream stream=null;
            try{
                byte[] bytes=Base64.decode(data,Base64.DEFAULT);
                BitmapFactory.Options bounds=new BitmapFactory.Options();
                bounds.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                if(bounds.outWidth<1||bounds.outWidth>640||bounds.outHeight<1||bounds.outHeight>640
                        ||!"image/jpeg".equals(bounds.outMimeType))continue;
                stream=file.startWrite();
                stream.write(bytes);
                file.finishWrite(stream);
            }catch(IllegalArgumentException | IOException e){
                if(stream!=null)file.failWrite(stream);
            }
        }
    }

    private static synchronized Bitmap read(Context c,String hash,String key){
        AtomicFile file=cached(c,hash,key);
        if(!file.getBaseFile().exists())return null;
        try(java.io.FileInputStream stream=file.openRead()){
            return BitmapFactory.decodeStream(stream);
        }catch(IOException ignored){return null;}
    }

    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        load();
    }

    @Override protected void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        artwork.setImageDrawable(null);
        artwork.setBackgroundColor(0);
        load();
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        if((w>h)!=(oldW>oldH)||oldW==0||oldH==0)load();
    }

    @Override protected void onDetachedFromWindow(){
        generation++;
        super.onDetachedFromWindow();
    }

    private void load(){
        if(!isAttachedToWindow()||getWidth()<=0||getHeight()<=0||!hash.matches("[a-f0-9]{64}"))return;
        final int token=++generation;
        String key=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE
                ?"landscape":"portrait";
        Context context=getContext().getApplicationContext();
        IO.execute(()->{
            if(token!=generation)return;
            Bitmap result=read(context,hash,key);
            if(result==null&&!BuildConfig.THEME_ORIGIN.isEmpty()){
                try{
                    byte[] bytes=ThemeFeed.get(BuildConfig.THEME_ORIGIN,
                            "/v1/designs/"+id+"/"+version,LIMIT,null,null);
                    if(bytes==null||!hash.equals(ThemeFeed.sha256(bytes)))return;
                    cache(context,new JSONObject(new String(bytes,StandardCharsets.UTF_8)),hash);
                    result=read(context,hash,key);
                }catch(IOException|JSONException|IllegalArgumentException ignored){return;}
            }
            if(result==null)return;
            Bitmap selected=result;
            post(()->{
                if(token!=generation)return;
                artwork.setBackgroundColor(selected.getPixel(0,0));
                artwork.setImageBitmap(selected);
            });
        });
    }
}
