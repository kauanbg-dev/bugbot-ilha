package dev.bugbot.island;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.location.Location;
import android.location.LocationManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.FrameLayout;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class IslandService extends Service {
    static final String[] LEAGUES = {"bra.1", "conmebol.libertadores", "conmebol.sudamericana", "uefa.champions", "eng.1", "esp.1", "ita.1", "ger.1"};
    // Visual da ilha vem da internet (GitHub Pages); se falhar, usa a cópia embutida no APK.
    static final String REMOTE_URL = "https://kauanbg-dev.github.io/bugbot-ilha/island.html";
    static final String LOCAL_URL = "file:///android_asset/island.html";
    static volatile IslandService instance;
    WindowManager wm;
    FrameLayout root;
    WebView web;
    WindowManager.LayoutParams lp;
    float density;
    final Handler ui = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        density = getResources().getDisplayMetrics().density;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel("island");
        NotificationChannel ch = new NotificationChannel("island_quiet", "Ilha (silencioso)", NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        nm.createNotificationChannel(ch);
        Notification n = new Notification.Builder(this, "island_quiet")
                .setSmallIcon(R.drawable.ic_eyes).setContentTitle("Bugbot Ilha")
                .setOngoing(true).setShowWhen(false).setVisibility(Notification.VISIBILITY_SECRET)
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        addOverlay();
    }

    android.app.PendingIntent act(String a) {
        Intent i = new Intent(this, IslandService.class).setAction(a);
        return android.app.PendingIntent.getService(this, a.hashCode(), i, android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction();
        if ("TOGGLE".equals(a)) toggle(-1, -1);
        else if ("OFF".equals(a)) stopSelf();
        return START_STICKY;
    }

    void addOverlay() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        root = new FrameLayout(this) {
            float sx, sy, ox, oy, dx0, dy0; long dt0; boolean drag, moved;
            @Override public boolean dispatchTouchEvent(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: dx0 = e.getRawX(); dy0 = e.getRawY(); dt0 = e.getEventTime(); moved = false; break;
                    case MotionEvent.ACTION_MOVE: if (Math.hypot(e.getRawX() - dx0, e.getRawY() - dy0) > slop * 2) moved = true; break;
                    case MotionEvent.ACTION_UP:
                        if (!moved && !drag && e.getEventTime() - dt0 < 600) toggle(e.getX() / density, e.getY() / density);
                        break;
                }
                return super.dispatchTouchEvent(e);
            }
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: sx = e.getRawX(); sy = e.getRawY(); ox = lp.x; oy = lp.y; drag = false; break;
                    case MotionEvent.ACTION_MOVE:
                        if (!open) { if (!drag && Math.hypot(e.getRawX() - sx, e.getRawY() - sy) > slop * 2) drag = true; }
                        return drag;
                }
                return false;
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (drag) {
                    if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                        lp.x = (int) (ox + e.getRawX() - sx); lp.y = (int) (oy + e.getRawY() - sy);
                        wm.updateViewLayout(this, lp);
                    } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) drag = false;
                    return true;
                }
                return false;
            }
        };
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.getSettings().setJavaScriptEnabled(true);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new android.webkit.WebViewClient() {
            boolean fellBack;
            @Override public void onReceivedError(WebView v, android.webkit.WebResourceRequest r, android.webkit.WebResourceError e) {
                if (r.isForMainFrame() && !fellBack) { fellBack = true; v.loadUrl(LOCAL_URL); }
            }
            @Override public void onReceivedHttpError(WebView v, android.webkit.WebResourceRequest r, android.webkit.WebResourceResponse e) {
                if (r.isForMainFrame() && !fellBack) { fellBack = true; v.loadUrl(LOCAL_URL); }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, android.webkit.WebResourceRequest r) { return true; } // não navega para outros sites
        });
        web.loadUrl(REMOTE_URL);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        lp = new WindowManager.LayoutParams((int) (110 * density), (int) (34 * density),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        // A barra de status fica por cima dos overlays e recebe os toques dessa faixa;
        // por isso a ilha fica logo abaixo dela, onde o toque chega.
        int sbId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int sb = sbId > 0 ? getResources().getDimensionPixelSize(sbId) : (int) (28 * density);
        lp.y = sb + (int) (2 * density);
        if (Build.VERSION.SDK_INT >= 30) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        else if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        wm.addView(root, lp);
    }

    @Override public void onDestroy() {
        instance = null;
        if (root != null) { wm.removeView(root); web.destroy(); }
        super.onDestroy();
    }

    boolean open;

    // Toque na ilha: fechada -> abre; aberta -> a página decide o que o toque faz (teclado, botões, fechar).
    // x < 0 vem do botão da notificação: alterna direto.
    void toggle(float x, float y) {
        if (web == null) return;
        if (!open || x < 0) flip();
        else web.evaluateJavascript("tapAt(" + x + "," + y + ")", null);
    }

    void pendingChanged() {
        if (web != null) web.evaluateJavascript("onPending()", null);
    }

    void flip() {
        open = !open;
        lp.width = (int) ((open ? 320 : 110) * density);
        lp.height = (int) ((open ? 440 : 34) * density);
        wm.updateViewLayout(root, lp);
        web.evaluateJavascript("setOpen(" + open + ")", null);
    }

    class Bridge {
        @JavascriptInterface public void setSize(final int w, final int h) {
            ui.post(() -> { lp.width = (int) (w * density); lp.height = (int) (h * density); wm.updateViewLayout(root, lp); });
        }
        @JavascriptInterface public String getPending() { return Pending.list(IslandService.this).toString(); }
        @JavascriptInterface public void resolvePending(String id) { Pending.remove(IslandService.this, id); }
        @JavascriptInterface public boolean bgConnected() { return BgFinance.connected(IslandService.this); }
        @JavascriptInterface public int bgQueued() { return BgFinance.queued(IslandService.this); }
        @JavascriptInterface public void bgSync() {
            new Thread(() -> {
                final String json = BgFinance.sync(IslandService.this);
                ui.post(() -> web.evaluateJavascript("onBgSummary(" + json + ")", null));
            }).start();
        }
        @JavascriptInterface public void bgAdd(String json) {
            try { BgFinance.enqueue(IslandService.this, new org.json.JSONObject(json)); } catch (Exception e) { return; }
            bgSync();
        }
        @JavascriptInterface public void collapse() { ui.post(() -> { if (open) flip(); }); }
        @JavascriptInterface public void close() { ui.post(IslandService.this::stopSelf); }
        @JavascriptInterface public void refresh() {
            new Thread(() -> {
                final String json = collect();
                ui.post(() -> web.evaluateJavascript("onInfo(" + json + ")", null));
            }).start();
        }
    }

    String collect() {
        JSONObject o = new JSONObject();
        try {
            // bateria do celular
            Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int lvl = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int st = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            o.put("battery", new JSONObject().put("pct", lvl * 100 / sc).put("charging", st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL));
            // próximo alarme
            AlarmManager.AlarmClockInfo a = ((AlarmManager) getSystemService(ALARM_SERVICE)).getNextAlarmClock();
            if (a != null) o.put("alarm", new SimpleDateFormat("EEE HH:mm", new Locale("pt", "BR")).format(new Date(a.getTriggerTime())));
            o.put("bt", bluetooth());
            weather(o);
            o.put("games", games());
        } catch (Exception e) { try { o.put("error", String.valueOf(e)); } catch (Exception ignored) {} }
        return o.toString();
    }

    JSONArray bluetooth() {
        JSONArray arr = new JSONArray();
        try {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return arr;
            BluetoothAdapter ad = ((BluetoothManager) getSystemService(BLUETOOTH_SERVICE)).getAdapter();
            if (ad == null || !ad.isEnabled()) return arr;
            for (BluetoothDevice d : ad.getBondedDevices()) {
                try {
                    boolean on = (Boolean) BluetoothDevice.class.getMethod("isConnected").invoke(d);
                    if (!on) continue;
                    int pct = -1;
                    try { pct = (Integer) BluetoothDevice.class.getMethod("getBatteryLevel").invoke(d); } catch (Throwable ignored) {}
                    arr.put(new JSONObject().put("name", d.getName()).put("pct", pct));
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return arr;
    }

    long wAt; String wCache;
    void weather(JSONObject o) {
        try {
            if (System.currentTimeMillis() - wAt < 600000 && wCache != null) { o.put("weather", new JSONObject(wCache)); return; }
            if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) { o.put("weatherNote", "Permita a localização no app"); return; }
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            Location best = null;
            for (String p : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                try { Location l = lm.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime())) best = l; } catch (Throwable ignored) {}
            }
            if (best == null) { o.put("weatherNote", "Sem localização ainda (abra o Maps uma vez)"); return; }
            String r = get("https://api.open-meteo.com/v1/forecast?latitude=" + best.getLatitude() + "&longitude=" + best.getLongitude() + "&current=temperature_2m,weather_code");
            JSONObject c = new JSONObject(r).getJSONObject("current");
            JSONObject w = new JSONObject().put("temp", Math.round(c.getDouble("temperature_2m"))).put("code", c.getInt("weather_code"));
            wCache = w.toString(); wAt = System.currentTimeMillis();
            o.put("weather", w);
        } catch (Throwable e) { try { o.put("weatherNote", "Clima indisponível"); } catch (Exception ignored) {} }
    }

    JSONArray games() {
        final JSONArray out = new JSONArray();
        List<Thread> ts = new ArrayList<>();
        for (final String lg : LEAGUES) {
            Thread t = new Thread(() -> {
                try {
                    JSONArray ev = new JSONObject(get("https://site.api.espn.com/apis/site/v2/sports/soccer/" + lg + "/scoreboard")).getJSONArray("events");
                    for (int i = 0; i < ev.length(); i++) {
                        JSONObject e = ev.getJSONObject(i);
                        JSONObject s = e.getJSONObject("status");
                        if (!"in".equals(s.getJSONObject("type").optString("state"))) continue;
                        JSONArray cs = e.getJSONArray("competitions").getJSONObject(0).getJSONArray("competitors");
                        JSONObject g = new JSONObject().put("clock", s.optString("displayClock"));
                        for (int k = 0; k < cs.length(); k++) {
                            JSONObject c = cs.getJSONObject(k);
                            String side = c.optString("homeAway");
                            g.put(side + "Name", c.getJSONObject("team").optString("shortDisplayName")).put(side + "Score", c.optString("score"));
                        }
                        synchronized (out) { out.put(g); }
                    }
                } catch (Throwable ignored) {}
            });
            ts.add(t); t.start();
        }
        for (Thread t : ts) { try { t.join(8000); } catch (InterruptedException ignored) {} }
        return out;
    }

    static String get(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(5000); c.setReadTimeout(6000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return sb.toString();
        }
    }
}
