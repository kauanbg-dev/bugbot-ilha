package dev.bugbot.island;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;

/**
 * Lê notificações só de apps de banco/carteira/SMS, procura valor + compra/recebimento e guarda uma sugestão.
 * Nada sai do celular. Só o valor, a descrição curta e o banco são guardados, nunca o texto inteiro.
 */
public class BankNotificationListener extends NotificationListenerService {
    static final String[] KEYS = {"nubank", "com.nu.", "itau", "bradesco", "santander", "intermedium", "bancointer", "bb.android",
            "c6bank", "mercadopago", "picpay", "caixa", "sicredi", "sicoob", "neon", "original", "btg", "walletnfc", "spay", "messaging"};

    static boolean watched(String pkg) {
        String p = pkg.toLowerCase();
        for (String k : KEYS) if (p.contains(k)) return true;
        return false;
    }

    static String label(String pkg) {
        String p = pkg.toLowerCase();
        if (p.contains("nubank") || p.contains("com.nu.")) return "Nubank";
        if (p.contains("itau")) return "Itaú";
        if (p.contains("bradesco")) return "Bradesco";
        if (p.contains("santander")) return "Santander";
        if (p.contains("intermedium") || p.contains("bancointer")) return "Inter";
        if (p.contains("bb.android")) return "Banco do Brasil";
        if (p.contains("c6bank")) return "C6 Bank";
        if (p.contains("mercadopago")) return "Mercado Pago";
        if (p.contains("picpay")) return "PicPay";
        if (p.contains("caixa")) return "Caixa";
        if (p.contains("walletnfc") || p.contains("spay")) return "Carteira";
        if (p.contains("messaging")) return "SMS";
        return "Banco";
    }

    static String str(CharSequence c) { return c == null ? "" : c.toString(); }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            String pkg = sbn.getPackageName();
            if (pkg.equals(getPackageName()) || !watched(pkg)) return;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            Bundle e = n.extras;
            String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
            CharSequence big = e.getCharSequence(Notification.EXTRA_BIG_TEXT);
            String text = str(big != null ? big : e.getCharSequence(Notification.EXTRA_TEXT));
            BankParser.Result r = BankParser.parse(title, text);
            if (r == null) return;
            JSONObject o = new JSONObject()
                    .put("id", Integer.toHexString((pkg + title + text).hashCode()))
                    .put("label", label(pkg)).put("t", r.type).put("v", r.cents).put("d", r.desc).put("ts", System.currentTimeMillis());
            if (Pending.add(this, o)) {
                final IslandService s = IslandService.instance;
                if (s != null) s.ui.post(s::pendingChanged);
            }
        } catch (Throwable ignored) {}
    }
}
