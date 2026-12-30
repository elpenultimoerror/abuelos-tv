package es.abuelostv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Pantalla de inicio: reloj, fecha y tres baldosas grandes. Nada más. */
public class MainActivity extends Activity {

    private View tdtTile;
    private boolean compact;
    private ImageView netIcon;
    private TextView netText;
    private ConnectivityManager connectivity;

    private final ConnectivityManager.NetworkCallback netCallback = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(Network network) {
            runOnUiThread(MainActivity.this::refreshNetwork);
        }

        @Override
        public void onLost(Network network) {
            runOnUiThread(MainActivity.this::refreshNetwork);
        }

        @Override
        public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
            runOnUiThread(MainActivity.this::refreshNetwork);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        connectivity = getSystemService(ConnectivityManager.class);
        setContentView(buildUi());
    }

    @Override
    protected void onStart() {
        super.onStart();
        refreshNetwork();
        connectivity.registerDefaultNetworkCallback(netCallback);
    }

    @Override
    protected void onStop() {
        connectivity.unregisterNetworkCallback(netCallback);
        super.onStop();
    }

    /** Icono de wifi junto a la hora; si no hay internet lo dice con palabras, para que sepan por qué no va Netflix. */
    private void refreshNetwork() {
        Network n = connectivity.getActiveNetwork();
        NetworkCapabilities caps = n == null ? null : connectivity.getNetworkCapabilities(n);
        boolean connected = caps != null;
        boolean online = connected && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);

        netIcon.setImageResource(connected ? R.drawable.ic_wifi : R.drawable.ic_wifi_off);
        int color = getColor(online ? R.color.text_dim : connected ? R.color.accent : R.color.alert);
        netIcon.setImageTintList(ColorStateList.valueOf(color));
        netText.setTextColor(color);
        netText.setText(connected ? R.string.net_no_internet : R.string.net_offline);
        // Invisible (no «gone»): la línea ocupa siempre su sitio y nada se mueve.
        netText.setVisibility(online ? View.INVISIBLE : View.VISIBLE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (App.introPending) {
            App.showIntro(this);
            return;
        }
        tdtTile.requestFocus();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_SETTINGS) {
            openSettings();
            return true;
        }
        // Es la pantalla de inicio: «Atrás» no tiene adónde ir.
        return keyCode == KeyEvent.KEYCODE_BACK || super.onKeyDown(keyCode, event);
    }

    /** Sin el launcher de Google, el botón de ajustes del mando no hace nada: lo abrimos nosotros. */
    private void openSettings() {
        open(Settings.ACTION_SETTINGS);
    }

    private void open(String action) {
        startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Menú del engranaje: lo que necesitas tú cuando vas a casa de tus padres. */
    private void showMenu() {
        CharSequence[] items = {
                getString(R.string.menu_settings),
                getString(R.string.menu_developer),
                getString(R.string.menu_pick_tdt)
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setItems(items, (d, which) -> {
                    if (which == 0) openSettings();
                    else if (which == 1) open(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                    else pickTdt();
                })
                .show();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(56), dp(40), dp(56), dp(40));

        // Cabecera: nombre a la izquierda, hora y fecha a la derecha.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        TextView brand = text(brandText(), 34, true);
        header.addView(brand);

        // Engranaje discreto junto al nombre: se llega pulsando «arriba» desde las baldosas.
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings);
        gear.setBackgroundResource(R.drawable.gear_bg);
        gear.setPadding(dp(10), dp(10), dp(10), dp(10));
        gear.setFocusable(true);
        gear.setClickable(true);
        gear.setContentDescription(getString(R.string.settings));
        gear.setOnClickListener(v -> showMenu());
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        gearLp.leftMargin = dp(18);
        header.addView(gear, gearLp);
        header.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setGravity(Gravity.END);
        header.addView(clockBox);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        // wrap_content explícito: con el valor por defecto (match_parent) la fila se estira y la hora se va a la izquierda.
        clockBox.addView(timeRow, new LinearLayout.LayoutParams(-2, -2));

        netIcon = new ImageView(this);
        LinearLayout.LayoutParams netLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        netLp.rightMargin = dp(16);
        timeRow.addView(netIcon, netLp);

        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm");
        time.setFormat12Hour("HH:mm");
        style(time, 60, true, getColor(R.color.text));
        timeRow.addView(time);

        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE, d 'de' MMMM");
        date.setFormat12Hour("EEEE, d 'de' MMMM");
        style(date, 24, false, getColor(R.color.text_dim));
        clockBox.addView(date);

        netText = text("", 22, true);
        LinearLayout.LayoutParams netTextLp = new LinearLayout.LayoutParams(-2, -2);
        netTextLp.topMargin = dp(8);
        clockBox.addView(netText, netTextLp);

        // Baldosas centradas en el espacio restante.
        LinearLayout tiles = new LinearLayout(this);
        tiles.setGravity(Gravity.CENTER);
        root.addView(tiles, new LinearLayout.LayoutParams(-1, 0, 1));

        // Zapi va junto a la TDT (las dos son «tele»); si hay 4 baldosas se hacen más estrechas para que quepan.
        String zapi = Apps.findByLabel(this, "zapi");
        compact = 1 + (zapi != null ? 1 : 0)
                + (Apps.banner(this, Apps.NETFLIX) != null ? 1 : 0)
                + (Apps.banner(this, Apps.YOUTUBE) != null ? 1 : 0) > 3;

        tdtTile = tile(getDrawable(R.drawable.ic_tdt), getString(R.string.tile_tdt));
        tdtTile.setOnClickListener(v -> openTdt());
        tdtTile.setOnLongClickListener(v -> {
            pickTdt();
            return true;
        });
        tiles.addView(tdtTile, tileParams());

        if (zapi != null) addAppTile(tiles, zapi, getString(R.string.tile_zapi));
        addAppTile(tiles, Apps.NETFLIX, getString(R.string.tile_netflix));
        addAppTile(tiles, Apps.YOUTUBE, getString(R.string.tile_youtube));
        return root;
    }

    private void addAppTile(LinearLayout tiles, String pkg, String label) {
        Drawable banner = Apps.banner(this, pkg);
        if (banner == null) return; // no instalada: no se muestra
        View t = tile(banner, label);
        t.setOnClickListener(v -> {
            Intent i = Apps.launch(this, pkg);
            if (i != null) startActivity(i);
            else Toast.makeText(this, R.string.not_installed, Toast.LENGTH_LONG).show();
        });
        tiles.addView(t, tileParams());
    }

    private View tile(Drawable image, String label) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundResource(R.drawable.tile_bg);
        t.setFocusable(true);
        t.setClickable(true);
        t.setLongClickable(true);

        ImageView img = new ImageView(this);
        img.setImageDrawable(image);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        t.addView(img, compact ? new LinearLayout.LayoutParams(dp(160), dp(90))
                : new LinearLayout.LayoutParams(dp(208), dp(117)));

        TextView name = text(label, compact ? 26 : 32, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(compact ? 12 : 14);
        t.addView(name, lp);
        return t;
    }

    /** Medidas pensadas para los 848 dp útiles de una tele 1080p (960 dp menos márgenes). */
    private LinearLayout.LayoutParams tileParams() {
        LinearLayout.LayoutParams lp = compact
                ? new LinearLayout.LayoutParams(dp(188), dp(200))
                : new LinearLayout.LayoutParams(dp(248), dp(220));
        int m = dp(compact ? 10 : 14);
        lp.setMargins(m, 0, m, 0);
        return lp;
    }

    private void openTdt() {
        Intent i = Apps.tdt(this);
        if (i != null) {
            startActivity(i);
        } else {
            Toast.makeText(this, R.string.no_tdt, Toast.LENGTH_LONG).show();
            pickTdt();
        }
    }

    /** Mantener OK sobre «Televisión»: elegir a mano cuál es la app de TDT (se recuerda). */
    private void pickTdt() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = Apps.tvApps(this);
        CharSequence[] names = new CharSequence[apps.size()];
        for (int i = 0; i < names.length; i++) names[i] = apps.get(i).loadLabel(pm);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pick_tdt)
                .setItems(names, (d, which) -> {
                    String pkg = apps.get(which).activityInfo.packageName;
                    Apps.saveTdt(this, pkg);
                    Intent i = Apps.launch(this, pkg);
                    if (i != null) startActivity(i);
                })
                .show();
    }

    private CharSequence brandText() {
        SpannableString s = new SpannableString("Abuelos TV");
        s.setSpan(new ForegroundColorSpan(getColor(R.color.accent)), 8, 10, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private TextView text(CharSequence value, int sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(value);
        style(tv, sp, bold, getColor(R.color.text));
        return tv;
    }

    private static void style(TextView tv, int sp, boolean bold, int color) {
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        tv.setIncludeFontPadding(false);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
