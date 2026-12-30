package es.abuelostv.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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

/** Intro «Abuelos TV» al encender (~2,6 s) y luego directo a la TDT. Cualquier tecla la salta. */
public class IntroActivity extends Activity {

    private static final long HOLD_MS = 2600;
    private static final long FADE_MS = 300;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private View content;
    private boolean leaving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.bg_top));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        content = box;

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.banner);
        box.addView(logo, new LinearLayout.LayoutParams(dp(320), dp(180)));

        TextView title = new TextView(this);
        SpannableString s = new SpannableString("Abuelos TV");
        s.setSpan(new ForegroundColorSpan(getColor(R.color.accent)), 8, 10, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(s);
        title.setTextColor(getColor(R.color.text));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 84);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setIncludeFontPadding(false);
        box.addView(title);

        View line = new View(this);
        line.setBackgroundColor(getColor(R.color.accent));
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(dp(360), dp(6));
        lineLp.topMargin = dp(18);
        box.addView(line, lineLp);

        TextView greeting = new TextView(this);
        greeting.setText(greeting());
        greeting.setTextColor(getColor(R.color.text_dim));
        greeting.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(-2, -2);
        gLp.topMargin = dp(22);
        box.addView(greeting, gLp);

        setContentView(root);

        logo.setAlpha(0f);
        logo.setScaleX(0.6f);
        logo.setScaleY(0.6f);
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650)
                .setInterpolator(new OvershootInterpolator(1.6f));

        title.setAlpha(0f);
        title.setTranslationY(dp(40));
        title.animate().alpha(1f).translationY(0f).setStartDelay(350).setDuration(600)
                .setInterpolator(new DecelerateInterpolator());

        line.setScaleX(0f);
        line.animate().scaleX(1f).setStartDelay(800).setDuration(500)
                .setInterpolator(new DecelerateInterpolator());

        greeting.setAlpha(0f);
        greeting.animate().alpha(1f).setStartDelay(1100).setDuration(500);

        handler.postDelayed(this::leave, HOLD_MS);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        leave();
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
        content.animate().cancel();
        content.animate().alpha(0f).setStartDelay(0).setDuration(FADE_MS).withEndAction(() -> {
            Intent tdt = Apps.tdt(this);
            startActivity(tdt != null ? tdt : new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            overridePendingTransition(0, 0);
        });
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
