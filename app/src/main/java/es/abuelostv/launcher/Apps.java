package es.abuelostv.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Saber qué abrir: Netflix, YouTube y, sobre todo, la app de TDT del televisor. */
final class Apps {

    static final String NETFLIX = "com.netflix.ninja";
    static final String YOUTUBE = "com.google.android.youtube.tv";

    private static final String PREFS = "abuelostv";
    private static final String KEY_TDT = "tdt_package";

    // Nombres típicos de la app de televisión en directo; de más a menos fiable.
    private static final Pattern STRONG = Pattern.compile("(?i)(tdt|live ?tv|canales|televisi|en directo)");
    private static final Pattern WEAK = Pattern.compile("(?i)\\btv\\b");
    private static final String[] NOT_TDT = {
            NETFLIX, YOUTUBE, "com.google.android.videos", "com.google.android.youtube",
            "com.google.android.apps.tv.launcherx", "com.android.vending", "com.android.tv.settings"
    };

    private Apps() {}

    static Intent launch(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i != null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    static Drawable banner(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        try {
            Drawable d = pm.getApplicationBanner(pkg);
            return d != null ? d : pm.getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    static void saveTdt(Context c, String pkg) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TDT, pkg).apply();
    }

    /** Intent para ver la TDT, o null si no se encuentra (entonces se ofrece elegirla). */
    static Intent tdt(Context c) {
        PackageManager pm = c.getPackageManager();

        String saved = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TDT, null);
        if (saved != null) {
            Intent i = launch(c, saved);
            if (i != null) return i;
        }

        // 1) La app que gestiona los canales del sintonizador. Se abre la app (no una entrada concreta):
        //    así conserva la última fuente que se usó (antena, satélite…) en vez de forzar la primera.
        TvInputManager tim = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
        if (tim != null) {
            for (TvInputInfo input : tim.getTvInputList()) {
                if (input.getType() != TvInputInfo.TYPE_TUNER) continue;
                Intent i = appFor(c, TvContract.buildChannelsUriForInput(input.getId()));
                if (i != null) return i;
            }
        }
        Intent generic = appFor(c, TvContract.Channels.CONTENT_URI);
        if (generic != null) return generic;

        // 2) Por el nombre de la app.
        ResolveInfo weak = null;
        for (ResolveInfo ri : tvApps(c)) {
            String label = String.valueOf(ri.loadLabel(pm));
            if (label.toLowerCase(Locale.ROOT).contains("zapi")) continue; // tiene su propia baldosa
            if (STRONG.matcher(label).find()) return launch(c, ri.activityInfo.packageName);
            if (weak == null && WEAK.matcher(label).find()) weak = ri;
        }
        return weak != null ? launch(c, weak.activityInfo.packageName) : null;
    }

    /** Intent de inicio de la app que abre ese contenido de TV, o null. */
    private static Intent appFor(Context c, Uri uri) {
        ResolveInfo ri = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_VIEW, uri), 0);
        // "android" es el selector de apps: si hay que elegir, no nos vale.
        if (ri == null || ri.activityInfo == null || "android".equals(ri.activityInfo.packageName)) return null;
        return launch(c, ri.activityInfo.packageName);
    }

    /** Paquete de la primera app de TV cuyo nombre contiene el texto (sin distinguir mayúsculas), o null. */
    static String findByLabel(Context c, String text) {
        PackageManager pm = c.getPackageManager();
        String needle = text.toLowerCase(Locale.ROOT);
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String label = String.valueOf(ri.loadLabel(pm)).toLowerCase(Locale.ROOT);
            if (label.contains(needle)) return ri.activityInfo.packageName;
        }
        return null;
    }

    /** Apps de TV instaladas (para el selector de TDT), sin nosotros ni las que seguro no son TDT. */
    static List<ResolveInfo> tvApps(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> out = new ArrayList<>();
        outer:
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(c.getPackageName())) continue;
            for (String no : NOT_TDT) if (pkg.equals(no)) continue outer;
            out.add(ri);
        }
        return out;
    }
}
