package es.abuelostv.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * En Google TV el botón Inicio abre siempre la pantalla de Google, sea cual sea el launcher.
 * Este servicio de accesibilidad lo intercepta y lleva a Abuelos TV. Así la pantalla de Google
 * puede seguir activa (panel del engranaje, guía de TV, resultados de voz) sin que tus padres la vean.
 * Lo activa el configurador del Mac por ADB.
 */
public class HomeKeyService extends AccessibilityService {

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
        // Solo nos interesan las teclas.
    }

    @Override
    public void onInterrupt() {
        // Nada que interrumpir.
    }
}
