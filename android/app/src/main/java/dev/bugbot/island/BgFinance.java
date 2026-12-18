package dev.bugbot.island;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Conversa com o BG Finance. A chave fica só neste celular; fila offline em SharedPreferences. */
final class BgFinance {
    static final String DEFAULT_URL = "https://bgfinancee.vercel.app";
    private static final Object LOCK = new Object();

    private BgFinance() {}

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("bugbot", Context.MODE_PRIVATE); }

    static String key(Context c) { return sp(c).getString("bg_key", ""); }
    static String url(Context c) {
        String u = sp(c).getString("bg_url", DEFAULT_URL).trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u.isEmpty() ? DEFAULT_URL : u;
    }
    static boolean connected(Context c) { return !key(c).isEmpty(); }
    static void save(Context c, String key, String url) {
        sp(c).edit().putString("bg_key", key.trim()).putString("bg_url", url.trim()).apply();
    }
    static int queued(Context c) { return outbox(c).length(); }

    private static JSONArray outbox(Context c) {
        try { return new JSONArray(sp(c).getString("bg_outbox", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    private static void setOutbox(Context c, JSONArray a) { sp(c).edit().putString("bg_outbox", a.toString()).apply(); }

    /** Coloca o lançamento na fila (com client_id para o servidor evitar duplicado). */
    static void enqueue(Context c, JSONObject entry) {
        synchronized (LOCK) {
            JSONArray a = outbox(c);
            a.put(entry);
            while (a.length() > 200) a.remove(0);
            setOutbox(c, a);
        }
    }

    /** Resultado: JSON do resumo, ou {"error":"auth"|"net"} . Envia a fila antes. */
    static String sync(Context c) {
        if (!connected(c)) return "{\"error\":\"nokey\"}";
        synchronized (LOCK) {
            JSONArray a = outbox(c);
            JSONArray keep = new JSONArray();
            boolean stop = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject e = a.optJSONObject(i);
                if (e == null) continue;
                if (stop) { keep.put(e); continue; }
                int code = request(c, "POST", "/island/transactions", e.toString(), null);
                if (code == 200 || code == 201 || code == 400) continue;          // enviado, duplicado ou inválido (descarta)
                keep.put(e);                                                       // 401, 429, 5xx, sem rede: tenta depois
                if (code == 401) return "{\"error\":\"auth\"}";
                stop = true;
            }
            setOutbox(c, keep);
            String[] body = new String[1];
            int code = request(c, "GET", "/island/summary", null, body);
            if (code == 401) return "{\"error\":\"auth\"}";
            if (code != 200 || body[0] == null) return "{\"error\":\"net\"}";
            return body[0];
        }
    }

    private static int request(Context c, String method, String path, String json, String[] out) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(url(c) + path).openConnection();
            h.setRequestMethod(method);
            h.setConnectTimeout(8000);
            h.setReadTimeout(12000);
            h.setRequestProperty("Authorization", "Bearer " + key(c));
            h.setRequestProperty("Accept", "application/json");
            if (json != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json");
                try (OutputStream o = h.getOutputStream()) { o.write(json.getBytes("UTF-8")); }
            }
            int code = h.getResponseCode();
            if (out != null && code == 200) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
                    String l;
                    while ((l = r.readLine()) != null) sb.append(l);
                }
                out[0] = sb.toString();
            }
            return code;
        } catch (Exception e) {
            return -1;
        } finally {
            if (h != null) h.disconnect();
        }
    }
}
