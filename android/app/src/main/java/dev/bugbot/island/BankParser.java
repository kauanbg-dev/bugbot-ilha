package dev.bugbot.island;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reconhece compras e recebimentos em textos de notificação de banco. Tudo local, nada é enviado. */
public class BankParser {
    public static class Result { public String type; public long cents; public String desc; }

    static final int CI = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    static final Pattern AMOUNT = Pattern.compile("R\\$\\s*((?:\\d{1,3}(?:\\.\\d{3})+|\\d+),\\d{2})");
    static final Pattern SKIP = Pattern.compile("oferta|empr[ée]stimo|promo[çc]|simul|cashback|convite|ganhe|aproveite|desconto", CI);
    static final Pattern IN = Pattern.compile("receb|dep[óo]sito|te enviou|enviou[^.]{0,40}(?:para|pra) voc[êe]|estorno|reembolso|cr[ée]dito em conta|caiu na sua conta", CI);
    static final Pattern OUT = Pattern.compile("compra|d[ée]bito|pagou|pagamento|\\bpago\\b|saque|voc[êe] enviou|enviad[oa]|fez um pix|transfer[êe]ncia|boleto", CI);
    static final Pattern AFTER = Pattern.compile("^\\W*(?:(?:aprovada|realizad[ao]|efetuad[ao])\\s+)?(?:(?:em|no|na|para|pra|com)\\s+|[-–]\\s*)([^.,;:\\n]{2,30})", CI);
    static final Pattern CAPS = Pattern.compile("^\\s+([A-Z0-9*][^.,;:\\n]{2,30})");
    static final Pattern BEFORE = Pattern.compile("(?:de|da|do)\\s+([^.,:;\\n0-9R$]{2,30})[:,.\\s]*$", CI);

    public static Result parse(String title, String text) {
        if (title == null) title = "";
        if (text == null) text = "";
        String full = title + " " + text;
        if (SKIP.matcher(full).find()) return null;
        Matcher m = AMOUNT.matcher(full);
        if (!m.find()) return null;
        String type = IN.matcher(full).find() ? "in" : OUT.matcher(full).find() ? "out" : null;
        if (type == null) return null;
        Result r = new Result();
        r.type = type;
        r.cents = Long.parseLong(m.group(1).replace(".", "").replace(",", ""));
        String desc = null;
        Matcher a = AFTER.matcher(full.substring(m.end()));
        if (a.find()) desc = a.group(1);
        else { Matcher c = CAPS.matcher(full.substring(m.end())); if (c.find()) desc = c.group(1); }
        if (desc == null) { Matcher b = BEFORE.matcher(full.substring(0, m.start())); if (b.find()) desc = b.group(1); }
        if (desc == null) desc = title;
        desc = desc.trim();
        if (desc.length() > 30) desc = desc.substring(0, 30);
        r.desc = desc;
        return r;
    }
}
