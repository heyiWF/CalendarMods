package org.mods.themes;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;

/** Day-scoped operations for the installed, bundled player only. */
final class StudioAgenda {
    private StudioAgenda() {}
    static final int LIMIT = 24;

    static LocalDate day(String key) {
        StudioFiles.check(key != null && key.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"));
        LocalDate date = LocalDate.parse(key);
        StudioFiles.check(date.getYear() >= 1901 && date.getYear() <= 2099);
        return date;
    }

    static synchronized JSONObject read(Context context, String key) throws JSONException {
        LocalDate date = day(key);
        return new JSONObject().put("items", StudioScheduleStore.items(context, date));
    }

    static synchronized JSONObject edit(Context context, JSONObject edit) throws JSONException {
        String op = edit.getString("op");
        LocalDate date = day(edit.getString("day"));
        String id = edit.getString("id");
        StudioFiles.check(id.length() <= 128 && !id.startsWith("import:"));
        boolean remove = op.equals("delete");
        StudioFiles.check(remove ? !id.isEmpty() : op.equals("save"));
        JSONArray rows = StudioScheduleStore.manual(context, date);
        int at = -1;
        for (int i = 0; i < rows.length(); i++) {
            if (id.equals(rows.getJSONObject(i).getString("id"))) at = i;
        }
        if (!id.isEmpty() && at < 0) return new JSONObject().put("error", "missing");
        if (at < 0 && rows.length() >= LIMIT) return new JSONObject().put("error", "full");
        if (remove) {
            StudioScheduleStore.remove(context, date, id);
        } else {
            StudioFiles.check(edit.get("title") instanceof String && edit.get("hour") instanceof Integer
                    && edit.get("minute") instanceof Integer);
            String title = edit.getString("title").trim();
            int hour = edit.getInt("hour"), minute = edit.getInt("minute");
            StudioFiles.check(!title.isEmpty() && title.length() <= 120 && title.indexOf('\n') < 0
                    && title.indexOf('\r') < 0);
            StudioFiles.check((hour == -1 && minute == -1) ||
                    (hour >= 0 && hour < 24 && minute >= 0 && minute < 60));
            StudioScheduleStore.save(context, date, id, title, hour, minute);
        }
        return read(context, date.toString());
    }
}
