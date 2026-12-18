package dev.bugbot.island;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fila de lançamentos sugeridos a partir de notificações de banco (guardada só no celular). */
class Pending {
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("bugbot", Context.MODE_PRIVATE); }

    static synchronized JSONArray list(Context c) {
        try { return new JSONArray(sp(c).getString("pending", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    /** false se essa notificação já foi vista (bancos repostam a mesma notificação). */
    static synchronized boolean add(Context c, JSONObject o) {
        try {
            String id = o.getString("id");
            JSONArray seen = new JSONArray(sp(c).getString("seen", "[]"));
            for (int i = 0; i < seen.length(); i++) if (id.equals(seen.getString(i))) return false;
            seen.put(id);
            JSONArray ns = new JSONArray();
            for (int i = Math.max(0, seen.length() - 100); i < seen.length(); i++) ns.put(seen.get(i));
            JSONArray l = list(c);
            l.put(o);
            JSONArray nl = new JSONArray();
            for (int i = Math.max(0, l.length() - 20); i < l.length(); i++) nl.put(l.get(i));
            sp(c).edit().putString("seen", ns.toString()).putString("pending", nl.toString()).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    static synchronized void remove(Context c, String id) {
        try {
            JSONArray l = list(c), nl = new JSONArray();
            for (int i = 0; i < l.length(); i++) if (!id.equals(l.getJSONObject(i).optString("id"))) nl.put(l.get(i));
            sp(c).edit().putString("pending", nl.toString()).apply();
        } catch (Exception ignored) {}
    }
}
