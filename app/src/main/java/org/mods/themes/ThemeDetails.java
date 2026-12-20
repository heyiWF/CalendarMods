package org.mods.themes;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.activity.ComponentDialog;
import org.json.JSONObject;
import java.util.Locale;

/** Shared store detail sheet. Previews are supplied by each host renderer. */
public final class ThemeDetails {
    private ThemeDetails() {}
    static boolean chinese(Context context){
        return "zh".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }
    private static String story(String id, boolean zh) {
        switch(id.replace("com.calendarmods.","")){
            case "pro.classic": return zh ? "经典数字时钟，突出时间和日期，可调整秒钟、冒号与日期排版。" : "A large digital clock with adjustable seconds, separator and date layout.";
            case "glass.atelier": return zh ? "金属刻度与透亮表面相叠，以指针细节呈现精密仪表的质感。" : "Polished metal markers and fine hands beneath a glass surface.";
            case "noir.instrument": return zh ? "深色仪表搭配独立秒盘，方便在低亮度环境下读时。" : "A dark dial and separate seconds register for dim rooms.";
            case "paper.station": return zh ? "纸张底色、墨色刻度与红色指针结合，像桌上的随身手账。" : "Ink markers and a red hand on warm paper.";
            case "orbit.neon": return zh ? "霓虹光环围绕表盘，以高对比色标出时间轨迹。" : "Bright neon rings trace the time around the dial.";
            case "digital.grid": return zh ? "以网格安排数字与辅助信息，让时间的层级更清晰。" : "A grid keeps the digits and secondary information in order.";
            case "typographic.poster": return zh ? "用大胆的大字与留白表现时间，适合远距离阅读。" : "Large type and open space make the time readable at a distance.";
            case "ultimate.dual_blocks": return zh ? "时与分分置在两块色面，便于一眼读出当前时间。" : "Two blocks of colour separate hours and minutes.";
            case "ultimate.orbit": return zh ? "环形轨道围绕时间展开，用色彩表现流动的节奏。" : "Coloured orbits track time around the digits.";
            case "ultimate.bubbles": return zh ? "圆润的气泡错落排列，给数字时钟带来轻快节奏。" : "Rounded bubbles frame a playful digital display.";
            case "ultimate.blend": return zh ? "用柔和的渐变衔接时间数字和背景，适合安静的桌面。" : "Soft gradients blend the digits into the background.";
            case "ultimate.ribbon": return zh ? "丝带般的色块串联时分，以清晰的数字作为视觉中心。" : "A ribbon of colour joins the hour and minute.";
            case "calendar.paper": return zh ? "明亮的纸张质感，整齐排列月历与当天信息。" : "A bright paper calendar with a month grid and daily details.";
            case "calendar.graphite": return zh ? "石墨色日历面板，在深色背景上突出今天和重要日期。" : "A graphite background highlights today and upcoming dates.";
            case "calendar.carbon": return zh ? "低亮度炭黑月历，用醒目的强调色区分当前日期。" : "An understated dark grid with a vivid marker for today.";
            case "calendar.poster": return zh ? "以海报式大字突出日期，搭配月视图与每日信息。" : "A poster-sized date alongside the month and daily notes.";
            case "calendar.agenda": return zh ? "将日程与月历并排呈现，集中浏览重要安排。" : "An agenda and month grid show appointments side by side.";
            case "golden": return zh ? "暖黄色纸面与醒目日期，重现传统台历的清晰层次。" : "A warm yellow desk calendar with a prominent date.";
            case "teddy": return zh ? "用冬日插画衬托月份与日期，让每天都像收到一封来信。" : "A winter illustration accompanies the month and date.";
            case "photo": return zh ? "把喜爱的照片放进日历，随时更换画面并调整裁切。" : "Frame a favourite photo and adjust the crop.";
            case "good-day": return zh ? "放大日期数字，用简洁的文字布局记录每个好日子。" : "Bold type puts the date at the centre of the page.";
            case "verse": return zh ? "以竖排文句与留白营造书页感，适合安静阅读。" : "Vertical verse and open space evoke a printed page.";
            case "almanac": return zh ? "复古黄历版式，集中展示农历、干支和每日宜忌。" : "A vintage almanac with lunar dates, solar terms and daily guidance.";
            case "hanging": return zh ? "模拟悬挂式日历，以清楚的层级突出今天。" : "A hanging page with a clear date hierarchy.";
            case "traditional": return zh ? "南洋手撕通胜风格，沿用传统纸历的红绿配色。" : "A traditional red and green tear-off calendar.";
            case "canton": return zh ? "岭南通胜风格，暖色纸面搭配红色日期和历法信息。" : "A Cantonese almanac in red ink on warm paper.";
            case "auspicious": return zh ? "传统红色皇历版式，突出日期、农历和黄历信息。" : "A red almanac with prominent date and lunar information.";
            case "peitaiyi": return zh ? "以电子老黄历的分区排版呈现日时与历法信息。" : "An electronic almanac with separate panels for the date and time.";
            default: return zh ? "内置主题，随应用一起提供。" : "Included with the app.";
        }
    }

    private static final int INK=0xff252238, MUTED=0xff605e73, PRIMARY=0xff5543ac;
    private static int dp(Context c,int n) {return Math.round(c.getResources().getDisplayMetrics().density*n);}
    private static boolean night(Context c){
        return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    private static TextView text(LinearLayout into,String label,int size,int color,boolean bold){
        Context c=into.getContext();
        TextView v=new TextView(c);
        v.setText(label);v.setTextSize(size);
        v.setTextColor(!night(c)?color:color==INK?0xfff5f2ff:color==MUTED?0xffc6c1d5:0xffc2b5ff);
        v.setTypeface(Typeface.DEFAULT,bold?Typeface.BOLD:Typeface.NORMAL);
        v.setPadding(0,dp(c,5),0,dp(c,5));v.setLineSpacing(dp(c,3),1);
        into.addView(v);return v;
    }
    private static GradientDrawable panel(Context c,int color){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(dp(c,24));return shape;
    }
    private static void row(LinearLayout box,String label,String value){
        LinearLayout line=new LinearLayout(box.getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(line,new LinearLayout.LayoutParams(-1,-2));
        text(line,label,14,MUTED,false).setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        text(line,value,14,INK,true).setLayoutParams(new LinearLayout.LayoutParams(0,-2,1.65f));
    }
    public static void show(Context c, View preview, String id, String name, String author, int version,
                            JSONObject info, boolean builtin, int fonts){
        boolean zh=chinese(c);
        if(info==null)info=new JSONObject();
        android.util.DisplayMetrics metrics=c.getResources().getDisplayMetrics();
        boolean wide=metrics.widthPixels>=dp(c,680) && metrics.widthPixels>metrics.heightPixels;
        ComponentDialog dialog=new ComponentDialog(c);
        if(dialog.getWindow()!=null)dialog.getWindow().requestFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad=dp(c,20);
        root.setPadding(pad,pad/2,pad,pad);
        root.setBackground(panel(c,night(c)?0xff201e29:0xfffaf9ff));
        root.setClipToOutline(true);
        LinearLayout head=new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(head,new LinearLayout.LayoutParams(-1,-2));
        String badge=builtin?(zh?"随应用内置":"INCLUDED"):(zh?"商店主题":"STORE THEME");
        text(head,badge,13,PRIMARY,true).setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView close=text(head,zh?"完成":"Done",16,PRIMARY,true);
        close.setMinWidth(dp(c,56));close.setMinHeight(dp(c,48));close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v->dialog.dismiss());

        LinearLayout body=new LinearLayout(c);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout hero=new FrameLayout(c);
        hero.setBackground(panel(c,night(c)?0xff3e3654:0xffe8e4fd));
        hero.setClipToOutline(true);
        hero.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        if (!(preview instanceof StudioSurface) && !info.optString("design").isEmpty()) {
            hero.addView(new StudioThumbnail(c,id,version,info),new FrameLayout.LayoutParams(-1,-1));
        }
        ScrollView scroll=new ScrollView(c);
        LinearLayout column=new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(column);
        if(wide){
            body.addView(hero,new LinearLayout.LayoutParams(0,-1,.46f));
            LinearLayout.LayoutParams side=new LinearLayout.LayoutParams(0,-1,.54f);
            side.setMarginStart(pad);
            body.addView(scroll,side);
        }else{
            body.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
            int height=Math.min(dp(c,320),Math.round(metrics.heightPixels*.34f));
            LinearLayout.LayoutParams top=new LinearLayout.LayoutParams(-1,height);
            top.bottomMargin=pad/2;
            column.addView(hero,top);
        }
        text(column,name,25,INK,true);
        text(column,(zh?"作者  ":"By  ")+author,15,PRIMARY,true);
        String description=builtin?story(id,zh):info.optString("description");
        text(column,description.isEmpty()?(zh?"作者暂未填写简介。":"No description yet."):description,15,MUTED,false);
        LinearLayout facts=new LinearLayout(c);facts.setOrientation(LinearLayout.VERTICAL);
        facts.setPadding(pad,pad/2,pad,pad/2);facts.setBackground(panel(c,night(c)?0xff322e42:0xffeeecfa));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=pad;
        column.addView(facts,params);
        row(facts,zh?"版本":"Version",builtin?"1.0":Integer.toString(version));
        row(facts,zh?"发布 / 更新":"Updated",builtin?"2026-12-13":info.optString("updated","—"));
        int count=info.optInt("fonts",fonts);
        row(facts,zh?"推荐字体":"Fonts",count==0?(zh?"0 · 系统默认":"0 · System"):count+(zh?" 款 · 随主题下载":" · Included"));
        long bytes=info.optLong("bytes");
        if(bytes>0||builtin)row(facts,zh?"主题大小":"Size",builtin?(zh?"已内置，无需下载":"Bundled"):
                String.format(Locale.getDefault(),bytes>=1048576?"%.2f MiB":"%.1f KiB",bytes/(bytes>=1048576?1048576d:1024d)));
        if(count>0)text(column,zh?"手动换字体后，按中文和非中文统一显示。恢复默认可重新使用作者为各图层指定的字体。":
                "Custom fonts replace layer choices. Restore defaults to use the designer’s fonts.",13,MUTED,false);
        dialog.setContentView(root);
        dialog.setOnDismissListener(ignored->{if(preview instanceof StudioSurface)((StudioSurface)preview).release();});
        dialog.show();
        android.view.Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setLayout(Math.min(dp(c,wide?860:500),(int)(metrics.widthPixels*.94f)),Math.min(dp(c,wide?540:800),(int)(metrics.heightPixels*.9f)));
        }
    }
}
