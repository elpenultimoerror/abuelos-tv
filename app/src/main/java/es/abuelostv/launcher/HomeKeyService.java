package es.abuelostv.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Servicio de accesibilidad con dos trabajos:
 * 1) El botón Inicio (que Google TV manda siempre a su pantalla) lleva a Abuelos TV.
 * 2) Si la pantalla de inicio de Google aparece sola (al encender, al acabar un cast…), se tapa al momento.
 * Solo se vigila la pantalla de inicio de Google, no el resto de su app: el panel del engranaje,
 * la guía y los resultados de voz siguen funcionando. Lo activa el configurador del Mac por ADB.
 */
public class HomeKeyService extends AccessibilityService {

    /** Actividades «pkg/clase» que hacen de pantalla de inicio y no son la nuestra. */
    private final Set<String> otherHomes = new HashSet<>();

    @Override
    protected void onServiceConnected() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo ri : getPackageManager().queryIntentActivities(home, 0)) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            otherHomes.add(ri.activityInfo.packageName + "/" + ri.activityInfo.name);
        }
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        return true; // consumimos pulsar y soltar: Google no se entera
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (event.getPackageName() == null || event.getClassName() == null) return;
        if (otherHomes.contains(event.getPackageName() + "/" + event.getClassName())) {
            App.onGoogleHome(this);
        }
    }

    @Override
    public void onInterrupt() {
        // Nada que interrumpir.
    }
}
