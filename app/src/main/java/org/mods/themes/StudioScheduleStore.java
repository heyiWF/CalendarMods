package org.mods.themes;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** CalendarMods has no native schedule repository. Share one local agenda across themes. */
final class StudioScheduleStore {
    private StudioScheduleStore() {}

    private static SharedPreferences store(Context context) {
        return context.getSharedPreferences("studio-agenda", Context.MODE_PRIVATE);
    }

    static JSONArray manual(Context context, LocalDate date) throws JSONException {
        return new JSONArray(store(context).getString(date.toString(), "[]"));
    }

    static JSONArray items(Context context, LocalDate date) throws JSONException {
        return manual(context, date);
    }

    static void remove(Context context, LocalDate date, String id) throws JSONException {
        change(context, date, id, null);
    }

    static void save(Context context, LocalDate date, String id, String title, int hour, int minute)
            throws JSONException {
        change(context, date, id, new JSONObject().put("id", id.isEmpty() ? UUID.randomUUID().toString() : id)
                .put("title", title).put("hour", hour).put("minute", minute));
    }

    private static void change(Context context, LocalDate date, String id, JSONObject replacement)
            throws JSONException {
        JSONArray current = manual(context, date);
        List<JSONObject> result = new ArrayList<>();
        for (int i = 0; i < current.length(); i++) {
            JSONObject row = current.getJSONObject(i);
            if (!row.getString("id").equals(id)) result.add(row);
            else if (replacement != null) result.add(replacement);
        }
        if (id.isEmpty()) result.add(replacement);
        result.sort(Comparator.comparingInt(r -> r.optInt("hour") * 60 + r.optInt("minute")));
        SharedPreferences.Editor editor = store(context).edit();
        if (result.isEmpty()) editor.remove(date.toString());
        else editor.putString(date.toString(), new JSONArray(result).toString());
        StudioFiles.check(editor.commit());
    }
}
