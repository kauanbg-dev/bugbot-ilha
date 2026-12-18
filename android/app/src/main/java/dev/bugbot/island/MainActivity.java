package dev.bugbot.island;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;

public class MainActivity extends Activity {
    TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundColor(Color.BLACK);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        l.setPadding(p, p * 2, p, p);
        l.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView t = new TextView(this);
        t.setText("Bugbot Ilha");
        t.setTextColor(0xFF7CF0C9);
        t.setTextSize(28);
        l.addView(t);

        status = new TextView(this);
        status.setTextColor(0xFFB8C2DA);
        status.setTextSize(15);
        status.setPadding(0, p / 2, 0, p);
        l.addView(status);

        l.addView(btn("1. Permitir exibir sobre outros apps", v -> {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        }));
        l.addView(btn("2. Permitir localização, avisos e Bluetooth", v -> {
            ArrayList<String> ps = new ArrayList<>();
            ps.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            if (Build.VERSION.SDK_INT >= 33) ps.add(Manifest.permission.POST_NOTIFICATIONS);
            if (Build.VERSION.SDK_INT >= 31) ps.add(Manifest.permission.BLUETOOTH_CONNECT);
            requestPermissions(ps.toArray(new String[0]), 1);
        }));
        l.addView(btn("3. Permitir ler notificações do banco", v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        final EditText key = new EditText(this);
        key.setHint("Chave da ilha do BG Finance (bgi_...)");
        key.setHintTextColor(0xFF6B7690);
        key.setTextColor(Color.WHITE);
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(BgFinance.key(this));
        l.addView(key);
        final EditText url = new EditText(this);
        url.setHint("Endereço do BG Finance");
        url.setHintTextColor(0xFF6B7690);
        url.setTextColor(Color.WHITE);
        url.setSingleLine(true);
        url.setText(BgFinance.url(this));
        l.addView(url);
        l.addView(btn("4. Salvar chave do BG Finance", v -> {
            BgFinance.save(this, key.getText().toString(), url.getText().toString());
            status.setText(BgFinance.connected(this) ? "Chave salva. Ligue a ilha de novo para atualizar." : "Chave removida: a ilha usa só os lançamentos locais.");
        }));
        l.addView(btn("5. Ligar a ilha", v -> {
            if (!Settings.canDrawOverlays(this)) { status.setText("Faltou a permissão do passo 1."); return; }
            Intent i = new Intent(this, IslandService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            status.setText("Ilha ligada! Ela aparece no topo da tela. Toque nela para abrir.");
        }));
        l.addView(btn("Desligar a ilha", v -> {
            stopService(new Intent(this, IslandService.class));
            status.setText("Ilha desligada.");
        }));
        setContentView(l);
    }

    Button btn(String text, android.view.View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(c);
        return b;
    }

    @Override protected void onResume() {
        super.onResume();
        boolean ov = Settings.canDrawOverlays(this);
        boolean loc = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        String en = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean nl = en != null && en.contains(getPackageName());
        status.setText((ov ? "✓" : "✗") + " Exibir sobre outros apps\n" + (loc ? "✓" : "✗") + " Localização (para o clima)\n"
                + (nl ? "✓" : "✗") + " Ler notificações do banco\n"
                + (nl ? "" : "\nSe o passo 3 estiver bloqueado: Info do app > ⋮ > Permitir configurações restritas."));
    }
}
