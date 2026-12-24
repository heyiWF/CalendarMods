package org.mods.themes;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.util.AtomicFile;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** The host owns the set of editable properties, their types and their limits.
 * Themes contribute ids and display labels, never native instructions or code. */
public final class StudioStyles {
    private StudioStyles() {}

    private static JSONObject table(Context c, String name) throws IOException, JSONException {
        try (InputStream input = c.getAssets().open("mods_studio/" + name);
             ByteArrayOutputStream data = new ByteArrayOutputStream()) {
            byte[] bytes = new byte[4096];
            int n;
            while ((n = input.read(bytes)) != -1) data.write(bytes, 0, n);
            String json = new String(data.toByteArray(), StandardCharsets.UTF_8);
            StudioFiles.check(json.startsWith("export default "));
            return new JSONObject(json.substring("export default ".length()));
        }
    }

    private static JSONArray rule(JSONObject[] tables, String kind, String prop) throws JSONException {
        StudioFiles.check(!"motif".equals(prop));
        for (JSONObject table : tables) {
            Iterator<String> groups = table.keys();
            while (groups.hasNext()) {
                String group = groups.next();
                if (!"*".equals(group) && !Arrays.asList(group.split(" ")).contains(kind)) continue;
                JSONArray entry = table.getJSONObject(group).optJSONArray(prop);
                if (entry != null) return entry;
            }
        }
        throw new JSONException("Unknown Studio property");
    }

    private static Object fallback(JSONObject l, String prop, JSONArray rule, String accent) throws JSONException {
        Object value = l.opt(prop);
        if (valid(prop, rule, value)) return value;
        Object def = rule.get(rule.length()-1);
        if ("accent".equals(def)) return "fill".equals(prop) ? accent : l.optString("accent", accent);
        if ("fill".equals(def)) return l.optString("fill", accent);
        if ("overflow".equals(prop) && l.optBoolean("wrap")) return "wrap";
        String kind = l.optString("kind");
        boolean calendar = "month".equals(kind) || "week".equals(kind);
        if ("size".equals(prop)) {
            if (calendar) return 14;
            if ("agenda".equals(kind)) return 15;
        }
        if ("weight".equals(prop)) {
            if (calendar || "agenda".equals(kind)) return 500;
            if ("analog".equals(kind) || "progress".equals(kind)) return 600;
        }
        return def;
    }

    static String describe(Context c, JSONObject doc) throws JSONException, IOException {
        JSONObject index = new JSONObject();
        JSONObject[] tables = null;
        JSONArray pages = doc.optJSONArray("pages");
        for (int p = -1; p < (pages == null ? 0 : pages.length()); p++) {
            JSONObject page = p == -1 ? doc : pages.getJSONObject(p);
            for (JSONObject board : new JSONObject[]{page, page.optJSONObject("landscape")}) {
                if (board == null) continue;
                JSONArray layers = board.getJSONArray("layers");
                for (int i = 0; i < layers.length(); i++) {
                    JSONObject layer = layers.getJSONObject(i);
                    if (!layer.has("bindings")) continue;
                    JSONObject bindings = layer.getJSONObject("bindings");
                    if (tables == null) tables = new JSONObject[]{table(c,"style-spec.js"), table(c,"element-spec.js")};
                    Iterator<String> props = bindings.keys();
                    while (props.hasNext()) {
                        String prop = props.next();
                        JSONObject binding = bindings.getJSONObject(prop);
                        String key = binding.getString("id"), label = binding.getString("label");
                        StudioFiles.check(binding.length() == 2 && key.matches("[a-zA-Z0-9_-]{1,48}")
                                && !label.trim().isEmpty() && label.length() <= 48);
                        JSONArray rule = rule(tables, layer.getString("kind"), prop);
                        JSONObject previous = index.optJSONObject(key);
                        if (previous != null) {
                            StudioFiles.check(prop.equals(previous.getString("prop")) && label.equals(previous.getString("label"))
                                    && rule.toString().equals(previous.getJSONArray("rule").toString()));
                            continue;
                        }
                        StudioFiles.check(index.length() < 64);
                        Object initial = fallback(layer, prop, rule, board.getString("accent"));
                        StudioFiles.check(valid(prop, rule, initial));
                        index.put(key, new JSONObject().put("prop",prop).put("label",label)
                                .put("rule",rule).put("initial",initial));
                    }
                }
            }
        }
        return index.toString();
    }

    private static JSONObject options(Context c, String id, int version) {
        SharedPreferences preferences = StudioFiles.preferences(c);
        String key = "options."+id+"."+version;
        try {
            String json = preferences.getString(key, null);
            if (json == null && StudioFiles.installed(c,id,version)) {
                // An older app may have already installed this theme.
                byte[] bytes = new AtomicFile(StudioFiles.header(c,id,version)).readFully();
                JSONObject meta = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
                json = describe(c, meta.getJSONObject("doc"));
                preferences.edit().putString(key,json).apply();
            }
            if (json != null) return new JSONObject(json);
        } catch (IOException | JSONException | IllegalArgumentException bad) {
            // A missing or damaged cache must not prevent opening Settings.
        }
        return new JSONObject();
    }

    public static String signature(Context c, String id) {
        return StudioFiles.preferences(c).getString("style."+id,"{}");
    }

    private static boolean valid(String prop, JSONArray rule, Object value) {
        Object type = rule.opt(1);
        if (value == null || value == JSONObject.NULL) return false;
        if (type instanceof Number) {
            if (!(value instanceof Number)) return false;
            double v = ((Number)value).doubleValue();
            boolean integer = Arrays.asList("petals","interval","segments","agendaRows").contains(prop);
            return v >= rule.optDouble(1) && v <= rule.optDouble(2) && (!integer || Math.rint(v) == v);
        }
        if ("color".equals(type)) return value instanceof String && value.toString().matches("#[a-fA-F0-9]{6}");
        if ("bool".equals(type)) return value instanceof Boolean;
        if ("text".equals(type)) return value instanceof String && value.toString().length() <= rule.optInt(2);
        return type instanceof JSONObject && (rule.opt(2) instanceof Number ? value instanceof Number : value instanceof String)
                && ((JSONObject) type).has(value.toString());
    }

    static String values(Context c, String id, int version) {
        JSONObject result = new JSONObject();
        try {
            JSONObject entries = options(c,id,version), saved = new JSONObject(signature(c,id));
            Iterator<String> keys = entries.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                JSONObject descriptor = entries.getJSONObject(key), stored = saved.optJSONObject(key);
                String prop = descriptor.getString("prop");
                if (stored != null && prop.equals(stored.optString("prop"))
                        && valid(prop,descriptor.getJSONArray("rule"),stored.opt("value")))
                    result.put(key,stored.get("value"));
            }
        } catch (JSONException bad) { return "{}"; }
        return result.toString();
    }

    static boolean save(Context c, String id, int version, String key, Object value) {
        try {
            JSONObject option = options(c,id,version).getJSONObject(key);
            String prop = option.getString("prop");
            if (value != null && !valid(prop,option.getJSONArray("rule"),value)) return false;
            JSONObject saved = new JSONObject(signature(c,id));
            if (value == null) saved.remove(key);
            else saved.put(key,new JSONObject().put("prop",prop).put("value",value));
            StudioFiles.preferences(c).edit().putString("style."+id,saved.toString()).apply();
            return true;
        } catch (JSONException | IllegalArgumentException bad) { return false; }
    }

    private static int dp(Context c, int n) {
        return Math.round(c.getResources().getDisplayMetrics().density*n);
    }

    private static String display(Context c, JSONArray rule, Object value) {
        boolean zh = ThemeDetails.chinese(c);
        if (value instanceof Boolean) return (Boolean)value ? (zh?"开":"On") : (zh?"关":"Off");
        JSONObject choices = rule.optJSONObject(1);
        if (choices != null) {
            if (zh) return choices.optString(value.toString(),value.toString());
            if ("half_second".equals(value)) return "0.5 s on, 0.5 s off";
            if ("one_second".equals(value)) return "1 s on, 1 s off";
            if ("每周起始".equals(rule.optString(0)))
                return "0".equals(value.toString())?"Sunday":"1".equals(value.toString())?"Monday":"Saturday";
            return value.toString().replace('_',' ');
        }
        if (value instanceof Double) return String.format(Locale.US,"%.2f", value).replaceFirst("\\.?0+$","");
        return value.toString();
    }

    /** Native controls in the current theme's style panel. */
    public static LinearLayout panel(Context c, String id, int version, Runnable changed) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        final boolean zh = ThemeDetails.chinese(c);
        try {
            JSONObject entries = options(c,id,version);
            if (entries.length() == 0) { panel.setVisibility(View.GONE); return panel; }
            JSONObject current = new JSONObject(values(c,id,version));
            TextView heading = new TextView(c);
            heading.setText((zh?"主题专属设置":"Theme settings")+" · "+entries.length());
            heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            heading.setTextSize(16);
            heading.setPadding(dp(c,8),dp(c,12),dp(c,8),dp(c,8));
            panel.addView(heading);
            Iterator<String> keys = entries.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                JSONObject item = entries.getJSONObject(key);
                JSONArray rule = item.getJSONArray("rule");
                String label = item.getString("label");
                TextView row = new TextView(c);
                row.setTag("studio-setting-"+key);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setTextSize(15);
                row.setMaxLines(3);
                row.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.setMinHeight(dp(c,52));
                row.setPadding(dp(c,10),dp(c,8),dp(c,10),dp(c,8));
                android.util.TypedValue bg = new android.util.TypedValue();
                c.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,bg,true);
                if (bg.resourceId != 0) row.setBackgroundResource(bg.resourceId);
                row.setFocusable(true);
                java.util.function.Consumer<JSONObject> refresh = saved -> {
                    try {
                        Object value = saved.has(key) ? saved.get(key) : item.get("initial");
                        row.setText(label+"    "+display(c,rule,value)+(saved.has(key)?"":"  · "+(zh?"默认":"Default"))+"   ›");
                        if ("color".equals(rule.opt(1))) {
                            android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
                            dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                            dot.setColor(Color.parseColor(value.toString()));
                            dot.setStroke(dp(c,1),0x55777777);
                            dot.setSize(dp(c,20),dp(c,20));
                            row.setCompoundDrawablesRelativeWithIntrinsicBounds(dot,null,null,null);
                            row.setCompoundDrawablePadding(dp(c,10));
                        }
                    } catch (JSONException bad) { row.setText(label); }
                };
                refresh.accept(current);
                row.setOnClickListener(v -> edit(c,id,version,key,item,() -> {
                    try { refresh.accept(new JSONObject(values(c,id,version))); }
                    catch (JSONException bad) { row.setText(label); }
                    changed.run();
                }));
                panel.addView(row,new LinearLayout.LayoutParams(-1,-2));
            }
        } catch (JSONException bad) { panel.setVisibility(View.GONE); }
        return panel;
    }

    private static void edit(Context c, String id, int version, String key, JSONObject item, Runnable changed) {
        boolean zh = ThemeDetails.chinese(c);
        JSONArray rule = item.optJSONArray("rule");
        Object type = rule.opt(1), initial = item.opt("initial");
        Object current = initial;
        try {
            JSONObject values = new JSONObject(values(c,id,version));
            if (values.has(key)) current = values.get(key);
        } catch (JSONException ignored) {}
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(c,22),dp(c,12),dp(c,22),dp(c,8));
        TextView hint = new TextView(c);
        hint.setText((zh?"作者默认值  ":"Author default  ") + display(c,rule,initial));
        hint.setMaxLines(4);
        body.addView(hint);
        List<Object> codes = new ArrayList<>();
        Spinner choices = new Spinner(c);
        EditText field = new EditText(c);
        if (type instanceof JSONObject || "bool".equals(type)) {
            if ("bool".equals(type)) { codes.add(true); codes.add(false); }
            else {
                Iterator<String> names = ((JSONObject)type).keys();
                while (names.hasNext()) {
                    String name = names.next();
                    if (initial instanceof Number) codes.add(Integer.valueOf(name));
                    else codes.add(name);
                }
            }
            List<String> labels = new ArrayList<>();
            for (Object code : codes) labels.add(display(c,rule,code));
            choices.setAdapter(new ArrayAdapter<>(c,android.R.layout.simple_spinner_dropdown_item,labels));
            choices.setSelection(Math.max(0,codes.indexOf(current)));
            choices.setContentDescription(item.optString("label"));
            choices.setTag("studio-setting-choice");
            body.addView(choices,new LinearLayout.LayoutParams(-1,dp(c,56)));
        } else {
            field.setHint(item.optString("label"));
            field.setTag("studio-setting-input");
            body.addView(field);
            if (type instanceof Number) {
                field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                hint.append("    ("+rule.opt(1)+" – "+rule.opt(2)+")");
            } else if ("color".equals(type)) {
                field.setSingleLine(true);
                field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
                LinearLayout colors = new LinearLayout(c);
                body.addView(colors);
                for (String hex : new String[]{"#151523","#FFFFFF","#DA3459","#E58524","#128665","#3771D9","#7957CE"}) {
                    Button swatch = new Button(c);
                    swatch.setContentDescription(hex);
                    swatch.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor(hex)));
                    swatch.setOnClickListener(v -> field.setText(hex));
                    colors.addView(swatch,new LinearLayout.LayoutParams(0,dp(c,48),1));
                }
            } else {
                field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(rule.optInt(2))});
                field.setMaxLines(8);
            }
            field.setText(current.toString());
        }
        ScrollView scroll = new ScrollView(c);
        scroll.addView(body);
        AlertDialog dialog = new AlertDialog.Builder(c).setTitle(item.optString("label")).setView(scroll)
                .setNegativeButton(android.R.string.cancel,null)
                .setNeutralButton(zh?"恢复默认":"Reset",(d,which) -> {
                    if (save(c,id,version,key,null)) changed.run();
                })
                .setPositiveButton(zh?"保存":"Save",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Object value = codes.isEmpty() ? field.getText().toString() : codes.get(choices.getSelectedItemPosition());
            if (type instanceof Number) {
                try { value = Double.valueOf(value.toString()); }
                catch (NumberFormatException bad) { field.setError(zh?"请输入数值":"Enter a number"); return; }
            }
            if (!save(c,id,version,key,value)) {
                field.setError("color".equals(type) ? "#RRGGBB" : zh?"请检查数值范围":"Check the range");
                return;
            }
            dialog.dismiss();
            changed.run();
        });
    }
}
