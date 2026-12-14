package org.mods.themes;

import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StudioUi {
    private StudioUi() {}
    private static final ExecutorService jobs=Executors.newSingleThreadExecutor();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static boolean alive(Context context){
        while(context instanceof ContextWrapper){
            if(context instanceof Activity){
                Activity a=(Activity)context;
                return !a.isFinishing()&&!a.isDestroyed();
            }
            context=((ContextWrapper)context).getBaseContext();
        }
        return true;
    }

    public static void shelf(Context c,String origin,String product,Runnable changed){
        boolean zh=ThemeDetails.chinese(c);
        if(origin.isEmpty()){
            Toast.makeText(c,zh?"离线模式，可在样式设置中选择已导入字体":"Offline. Choose installed fonts in Style.",Toast.LENGTH_LONG).show();
            return;
        }
        jobs.execute(()->{
            try {
                JSONArray fonts=StudioFiles.shelf(origin,product);
                String[] names=new String[fonts.length()];
                for(int i=0;i<fonts.length();i++){
                    JSONObject f=fonts.getJSONObject(i);
                    names[i]=f.getString("title")+"  ·  "+(f.getInt("size")+1023)/1024+" KiB\n"
                            +f.getString("author")+" · "+f.getString("license");
                }
                main.post(()->{
                    if(!alive(c))return;
                    AlertDialog.Builder dialog=new AlertDialog.Builder(c).setTitle(zh?"字体商店":"Font store");
                    if(names.length==0)dialog.setMessage(zh?"暂时没有上架字体":"No fonts available");
                    else dialog.setItems(names,(d,i)->download(c,origin,fonts.optJSONObject(i),changed));
                    dialog.setNegativeButton(android.R.string.cancel,null).show();
                });
            }catch(Exception ex){failed(c);}
        });
    }
    private static void failed(Context c){
        main.post(()->{if(alive(c))Toast.makeText(c,ThemeDetails.chinese(c)?"获取失败，请稍后重试":"Download failed",Toast.LENGTH_LONG).show();});
    }
    private static void download(Context c,String origin,JSONObject item,Runnable changed){
        jobs.execute(()->{
            try{
                StudioFiles.importFont(c,origin,item);
                main.post(()->{
                    if(!alive(c))return;
                    Toast.makeText(c,ThemeDetails.chinese(c)?"已导入，可在样式中使用":"Font imported",Toast.LENGTH_SHORT).show();
                    changed.run();
                });
            }catch(Exception ex){failed(c);}
        });
    }

    private static Spinner select(Context c,LinearLayout parent,String caption,List<String> names,int selected){
        TextView label=new TextView(c);
        int pad=Math.round(12*c.getResources().getDisplayMetrics().density);
        label.setPadding(0,pad,0,0);label.setText(caption);parent.addView(label);
        Spinner input=new Spinner(c);
        input.setAdapter(new ArrayAdapter<>(c,android.R.layout.simple_spinner_dropdown_item,names));
        input.setSelection(Math.max(0,selected));
        parent.addView(input,new LinearLayout.LayoutParams(-1,pad*4));
        return input;
    }
    private static void roleSettings(Context c,String id,LinearLayout body,List<String> fonts,List<String> hashes,
                                     List<Runnable> saves){
        boolean zh=ThemeDetails.chinese(c);
        JSONObject options=StudioFiles.rules(c,id);
        String[] titles=zh?new String[]{"时间文字","日期文字","辅助文字"}:new String[]{"Time","Date","Supporting text"};
        List<String> transitions=zh?Arrays.asList("跟随主题","无","淡入淡出","上滑","下滑","右滑","缩放","翻转","扫描"):
                Arrays.asList("Theme","None","Fade","Slide up","Slide down","Slide right","Scale","Flip","Scan");
        List<String> sizes=Arrays.asList(zh?"跟随设置":"Default","60%","75%","90%","100%","110%","125%","150%","175%","200%");
        List<String> choices=new ArrayList<>(fonts);
        choices.set(0,zh?"沿用当前字体":"Current fonts");
        for(int i=0;i<StudioFiles.ROLES.length;i++){
            String key=StudioFiles.ROLES[i];
            JSONObject stored=options.optJSONObject(key);
            JSONObject r=stored!=null?stored:new JSONObject();
            Button heading=new Button(c);
            heading.setText(titles[i]);heading.setAllCaps(false);
            body.addView(heading,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout group=new LinearLayout(c);group.setOrientation(LinearLayout.VERTICAL);
            group.setVisibility(View.GONE);body.addView(group);
            heading.setOnClickListener(v->group.setVisibility(group.getVisibility()==View.GONE?View.VISIBLE:View.GONE));
            Spinner font=select(c,group,zh?"本类专用字体":"Font for this role",choices,hashes.indexOf(r.optString("font")));
            Spinner scale=select(c,group,zh?"字号比例":"Text size",sizes,sizes.indexOf(Math.round(r.optDouble("scale",0)*100)+"%"));
            Spinner motion=select(c,group,zh?"内容切换动画":"Transition",transitions,Arrays.asList(StudioFiles.MOTIONS).indexOf(r.optString("motion")));
            saves.add(()->{
                try{
                    String face=hashes.get(font.getSelectedItemPosition());
                    r.put("font",face.isEmpty()?null:face);
                    r.put("scale",scale.getSelectedItemPosition()==0?null:Double.parseDouble(scale.getSelectedItem().toString().replace("%",""))/100);
                    r.put("motion",motion.getSelectedItemPosition()==0?null:StudioFiles.MOTIONS[motion.getSelectedItemPosition()]);
                    options.put(key,r);
                }catch(org.json.JSONException ex){throw new IllegalStateException(ex);}
            });
        }
        saves.add(()->StudioFiles.saveRules(c,id,options));
    }

    public static void fonts(Context c,String id,String origin,String product,Runnable changed){
        boolean zh=ThemeDetails.chinese(c);
        Map<String,String> faces=StudioFiles.faces(c);
        List<String> hashes=new ArrayList<>();hashes.add("");hashes.addAll(faces.keySet());
        List<String> names=new ArrayList<>();names.add(zh?"系统默认":"System");names.addAll(faces.values());
        LinearLayout body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*c.getResources().getDisplayMetrics().density);body.setPadding(pad,pad/2,pad,pad/2);
        TextView help=new TextView(c);
        help.setText(zh?"更换下方字体会覆盖作者推荐。展开文字类别可单独调整字体、大小和动画。恢复默认可清除全部覆盖。":
                "Changing either font replaces recommendations. Expand a role for its font, size and animation. Restore defaults clears all overrides.");
        body.addView(help);
        Spinner[] inputs=new Spinner[2];
        for(int i=0;i<2;i++)inputs[i]=select(c,body,i==0?(zh?"中文":"Chinese"):(zh?"非中文":"Other scripts"),
                names,hashes.indexOf(StudioFiles.choice(c,id,i==0)));
        List<Runnable> saves=new ArrayList<>();
        if(id.startsWith("remote.clock.studio.")||id.startsWith("remote.calendar.studio."))
            roleSettings(c,id,body,names,hashes,saves);
        ScrollView scroll=new ScrollView(c);scroll.addView(body);
        AlertDialog.Builder dialog=new AlertDialog.Builder(c).setTitle(zh?"主题文字":"Theme typography").setView(scroll)
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(zh?"保存":"Save",(d,i)->{
                String han=hashes.get(inputs[0].getSelectedItemPosition()),other=hashes.get(inputs[1].getSelectedItemPosition());
                if(StudioFiles.custom(c,id)||!han.isEmpty()||!other.isEmpty())StudioFiles.override(c,id,han,other);
                for(Runnable save:saves)save.run();
                changed.run();
            });
        if(!origin.isEmpty())dialog.setNeutralButton(zh?"字体商店":"Font store",
            (d,i)->shelf(c,origin,product,()->fonts(c,id,origin,product,changed)));
        dialog.show();
    }

    public static void confirmReset(Context c,Runnable action){
        boolean zh=ThemeDetails.chinese(c);
        new AlertDialog.Builder(c).setTitle(zh?"恢复默认":"Restore defaults")
            .setMessage(zh?"仅重置当前主题的样式和字体。已安装的字体、主题顺序与收藏会保留。":
                    "Reset this theme’s style and fonts? Installed fonts, order and favorites are kept.")
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(android.R.string.ok,(d,i)->action.run()).show();
    }
}
