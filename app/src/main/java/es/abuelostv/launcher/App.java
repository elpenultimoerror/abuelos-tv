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
    /** Si la pantalla de Google aparece en estos primeros segundos tras encender, la intro se repite. */
    private static final long WAKE_WINDOW_MS = 10_000;

    /** true al arrancar el proceso (encendido en frío): la primera pantalla de inicio muestra la intro. */
    static boolean introPending = true;
    private static long lastIntroAt = -INTRO_COOLDOWN_MS;

    @Override
    public void onCreate() {
        super.onCreate();
        registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (SystemClock.elapsedRealtime() - lastIntroAt >= INTRO_COOLDOWN_MS) startIntro(context);
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_ON));
    }

    static void startIntro(Context context) {
        introPending = false;
        lastIntroAt = SystemClock.elapsedRealtime();
        context.startActivity(new Intent(context, IntroActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    /**
     * Google TV abre su pantalla de inicio por su cuenta (sobre todo al encender). La tapamos:
     * justo después de encender, con la intro; el resto del tiempo, con Abuelos TV.
     */
    static void onGoogleHome(Context context) {
        if (introPending || SystemClock.elapsedRealtime() - lastIntroAt < WAKE_WINDOW_MS) {
            startIntro(context);
        } else {
            context.startActivity(new Intent(context, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
    }
}
