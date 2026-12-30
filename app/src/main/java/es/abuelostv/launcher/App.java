package es.abuelostv.launcher;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;

/**
 * Proceso del launcher. Como es la pantalla de inicio, Android lo mantiene vivo,
 * así que aquí escuchamos el encendido de pantalla para mostrar la intro.
 */
public class App extends Application {

    private static final long INTRO_COOLDOWN_MS = 15_000;

    /** true al arrancar el proceso (encendido en frío): la primera pantalla de inicio muestra la intro. */
    static boolean introPending = true;
    private static long lastIntroAt = -INTRO_COOLDOWN_MS;

    @Override
    public void onCreate() {
        super.onCreate();
        registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                showIntro(context);
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_ON));
    }

    static void showIntro(Context context) {
        long now = SystemClock.elapsedRealtime();
        introPending = false;
        if (now - lastIntroAt < INTRO_COOLDOWN_MS) return;
        lastIntroAt = now;
        context.startActivity(new Intent(context, IntroActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }
}
