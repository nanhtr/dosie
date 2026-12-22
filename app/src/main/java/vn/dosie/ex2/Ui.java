package vn.dosie.ex2;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.TextView;

/** Mau va kich thuoc chung: nut to, chu lon de bam khi ngoi tren xe. */
final class Ui {
    static final int BG = Color.parseColor("#0E1116");
    static final int CARD = Color.parseColor("#1A1F27");
    static final int ACCENT = Color.parseColor("#1E6FD9");
    static final int TEXT = Color.parseColor("#F2F4F7");
    static final int MUTED = Color.parseColor("#9AA4B2");

    private Ui() {
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    static GradientDrawable rounded(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static Button button(Context c, String label, boolean primary) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setTextColor(TEXT);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 64));
        int pad = dp(c, 20);
        b.setPadding(pad, 0, pad, 0);
        b.setBackground(rounded(primary ? ACCENT : CARD, dp(c, 14)));
        return b;
    }
}
