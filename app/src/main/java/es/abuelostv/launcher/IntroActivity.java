package es.abuelostv.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * Intro «Abuelos TV» al encender: la tele aparece, el corazón late dos veces, entra el nombre y el saludo.
 * Cuando termina (unos 3,5 s) abre la TDT. Solo OK o Atrás la saltan, y no antes de 1 s.
 */
public class IntroActivity extends Activity {

    private static final long START_DELAY_MS = 350;   // da tiempo a que el panel se encienda
    private static final long END_MS = 3300;          // fin de la intro (sin contar el fundido)
    private static final long FADE_MS = 350;
    private static final long SKIP_AFTER_MS = 1000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private View content, tv, heart, title, line, greeting;
    private boolean started, leaving;
    private long startedAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.bg_top));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(box, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        content = box;

        FrameLayout logo = new FrameLayout(this);
        tv = image(R.drawable.intro_tv);
        heart = image(R.drawable.intro_heart);
        logo.addView(tv, new FrameLayout.LayoutParams(-1, -1));
        logo.addView(heart, new FrameLayout.LayoutParams(-1, -1));
        box.addView(logo, centered(dp(320), dp(180), 0));

        SpannableString name = new SpannableString("Abuelos TV");
        name.setSpan(new ForegroundColorSpan(getColor(R.color.accent)), 8, 10, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title = text(name, 84, true, R.color.text);
        box.addView(title, centered(-1, -2, dp(6)));

        line = new View(this);
        line.setBackgroundColor(getColor(R.color.accent));
        box.addView(line, centered(dp(360), dp(6), dp(18)));

        greeting = text(greeting(), 34, false, R.color.text_dim);
        box.addView(greeting, centered(-1, -2, dp(24)));

        setContentView(root);

        // Estado inicial: todo oculto hasta que empiece la animación.
        tv.setAlpha(0f);
        heart.setScaleX(0f);
        heart.setScaleY(0f);
        title.setAlpha(0f);
        line.setScaleX(0f);
        greeting.setAlpha(0f);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !started) {
            started = true;
            handler.postDelayed(this::play, START_DELAY_MS);
        }
    }

    private void play() {
        startedAt = System.currentTimeMillis();
        heart.setPivotX(heart.getWidth() / 2f);
        heart.setPivotY(heart.getHeight() * 107f / 180f); // centro del corazón en el dibujo

        tv.setScaleX(0.7f);
        tv.setScaleY(0.7f);
        tv.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(d(600)).setInterpolator(new OvershootInterpolator(1.4f));

        heart.animate().scaleX(1f).scaleY(1f)
                .setStartDelay(d(450)).setDuration(d(350)).setInterpolator(new OvershootInterpolator(2f))
                .withEndAction(() -> beat(2));

        title.setTranslationY(dp(40));
        title.animate().alpha(1f).translationY(0f)
                .setStartDelay(d(700)).setDuration(d(600)).setInterpolator(new DecelerateInterpolator());

        line.animate().scaleX(1f)
                .setStartDelay(d(1000)).setDuration(d(500)).setInterpolator(new DecelerateInterpolator());

        greeting.setTranslationY(dp(16));
        greeting.animate().alpha(1f).translationY(0f)
                .setStartDelay(d(1400)).setDuration(d(500)).setInterpolator(new DecelerateInterpolator());

        handler.postDelayed(this::leave, END_MS);
    }

    /** Latido: crece y vuelve, las veces indicadas. */
    private void beat(int times) {
        if (times == 0 || leaving) return;
        heart.animate().scaleX(1.18f).scaleY(1.18f).setStartDelay(d(150)).setDuration(d(160))
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> heart.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(d(220))
                        .withEndAction(() -> beat(times - 1)));
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean skipKey = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_BACK;
        if (skipKey && started && System.currentTimeMillis() - startedAt > SKIP_AFTER_MS) leave();
        // Las demás teclas (la de encendido incluida) no cortan la intro.
        return true;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void leave() {
        if (leaving) return;
        leaving = true;
        handler.removeCallbacksAndMessages(null);
        content.animate().alpha(0f).setStartDelay(0).setDuration(d(FADE_MS)).withEndAction(() -> {
            Intent tdt = Apps.tdt(this);
            startActivity(tdt != null ? tdt : new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });
    }

    /**
     * Las animaciones de la tele van a 0,5× (lo pusimos para que el sistema vaya ágil),
     * así que compensamos para que la intro dure lo que debe.
     */
    private long d(long ms) {
        float scale = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale > 0f ? (long) (ms / scale) : ms;
    }

    private ImageView image(int res) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        return v;
    }

    private TextView text(CharSequence value, int sp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(getColor(color));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    private static LinearLayout.LayoutParams centered(int w, int h, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = top;
        return lp;
    }

    private static String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h >= 6 && h < 13) return "Buenos días";
        if (h >= 13 && h < 21) return "Buenas tardes";
        return "Buenas noches";
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
