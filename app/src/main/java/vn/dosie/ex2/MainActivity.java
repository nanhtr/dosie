package vn.dosie.ex2;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Man hinh chinh: dong ho, ngay, thoi tiet, nut "Do xe", ung dung yeu thich va tat ca ung dung.
 * Bam giu mot ung dung de ghim / bo ghim vao "Yeu thich".
 */
public class MainActivity extends Activity {

    private static final int REQ_LOCATION = 3;
    private static final String PREFS = "home";
    private static final String KEY_FAVS = "favorites";
    private static final String KEY_FAVS_INIT = "favorites_init";

    /** Ha Noi - dung khi chua co vi tri. */
    private static final double DEFAULT_LAT = 21.0285;
    private static final double DEFAULT_LON = 105.8542;

    /** Tu ghim lan dau neu xe co cai cac app nay. */
    private static final String[] DEFAULT_FAV_KEYWORDS = {"maps", "youtube", "vietmap", "spotify", "zing"};

    private static final String[] WEEKDAYS = {"Chủ Nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView clock;
    private TextView date;
    private TextView weather;
    private GridLayout favGrid;
    private GridLayout allGrid;
    private TextView favHint;
    private SharedPreferences prefs;
    private long lastWeatherMs;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            if (System.currentTimeMillis() - lastWeatherMs > 20 * 60_000L) {
                loadWeather();
            }
            main.postDelayed(this, 15_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildUi();
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(tick);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_LOCATION) {
            loadWeather();
        }
    }

    private void buildUi() {
        boolean landscape = getResources().getDisplayMetrics().widthPixels >= getResources().getDisplayMetrics().heightPixels;
        int pad = Ui.dp(this, 28);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(pad, pad, pad, pad);

        // --- Cot trai: dong ho, thoi tiet, do xe ---
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setBackground(Ui.rounded(Ui.CARD, Ui.dp(this, 20)));
        int ip = Ui.dp(this, 28);
        left.setPadding(ip, ip, ip, ip);

        clock = Ui.text(this, "--:--", 96, Ui.TEXT);
        clock.setIncludeFontPadding(false);
        date = Ui.text(this, "", 24, Ui.MUTED);
        weather = Ui.text(this, "Đang tải thời tiết...", 26, Ui.TEXT);
        left.addView(clock);
        left.addView(date);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = Ui.dp(this, 24);
        left.addView(weather, wlp);

        View spacer = new View(this);
        left.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        Button probe = Ui.button(this, "Dò thông số xe", true);
        probe.setOnClickListener(v -> startActivity(new Intent(this, ProbeActivity.class)));
        left.addView(probe, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView ver = Ui.text(this, "EX2 Lab " + Report.BuildConfigShim.version(this), 14, Ui.MUTED);
        ver.setPadding(0, Ui.dp(this, 10), 0, 0);
        left.addView(ver);

        // --- Cot phai: ung dung ---
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.addView(Ui.text(this, "Yêu thích", 22, Ui.TEXT));
        favHint = Ui.text(this, "Bấm giữ một ứng dụng bên dưới để ghim vào đây.", 16, Ui.MUTED);
        right.addView(favHint);
        favGrid = new GridLayout(this);
        right.addView(favGrid);
        TextView allTitle = Ui.text(this, "Tất cả ứng dụng", 22, Ui.TEXT);
        allTitle.setPadding(0, Ui.dp(this, 20), 0, 0);
        right.addView(allTitle);
        allGrid = new GridLayout(this);
        right.addView(allGrid);
        ScrollView rs = new ScrollView(this);
        rs.addView(right);

        if (landscape) {
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 4f);
            llp.rightMargin = Ui.dp(this, 24);
            root.addView(left, llp);
            root.addView(rs, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 6f));
        } else {
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            llp.bottomMargin = Ui.dp(this, 24);
            root.addView(left, llp);
            root.addView(rs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        setContentView(root);
        updateClock();
        loadApps();
    }

    private void updateClock() {
        Calendar c = Calendar.getInstance();
        clock.setText(String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
        date.setText(String.format(Locale.ROOT, "%s, %02d/%02d/%d", WEEKDAYS[c.get(Calendar.DAY_OF_WEEK) - 1],
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)));
    }

    // ---------------- Thoi tiet ----------------

    private void loadWeather() {
        lastWeatherMs = System.currentTimeMillis();
        double lat = DEFAULT_LAT;
        double lon = DEFAULT_LON;
        boolean located = false;
        Location loc = lastLocation();
        if (loc != null) {
            lat = loc.getLatitude();
            lon = loc.getLongitude();
            located = true;
        }
        final double fLat = lat;
        final double fLon = lon;
        final boolean fLocated = located;
        new Thread(() -> {
            String text;
            try {
                Weather.Now w = Weather.fetch(fLat, fLon);
                text = String.format(Locale.ROOT, "%.0f°C  %s", w.tempC, w.label)
                        + (fLocated ? "" : "\n(Hà Nội - chưa có vị trí xe)");
            } catch (Throwable t) {
                text = "Không tải được thời tiết\n(kiểm tra Wi-Fi / 4G của xe)";
                lastWeatherMs = System.currentTimeMillis() - 18 * 60_000L; // thu lai sau ~2 phut
            }
            final String ft = text;
            main.post(() -> weather.setText(ft));
        }, "weather").start();
    }

    private Location lastLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) {
            return null;
        }
        Location best = null;
        for (String p : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) {
                    best = l;
                }
            } catch (Throwable ignored) {
            }
        }
        return best;
    }

    // ---------------- Ung dung ----------------

    private static final class AppEntry {
        String pkg;
        String label;
        Drawable icon;
    }

    private void loadApps() {
        if (allGrid == null) {
            return;
        }
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
        List<AppEntry> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || !seen.add(pkg)) {
                continue;
            }
            AppEntry e = new AppEntry();
            e.pkg = pkg;
            e.label = String.valueOf(ri.loadLabel(pm));
            e.icon = ri.loadIcon(pm);
            apps.add(e);
        }
        Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));

        Set<String> favs = favorites(apps);
        List<AppEntry> favApps = new ArrayList<>();
        for (AppEntry e : apps) {
            if (favs.contains(e.pkg)) {
                favApps.add(e);
            }
        }
        favHint.setVisibility(favApps.isEmpty() ? View.VISIBLE : View.GONE);
        fill(favGrid, favApps);
        fill(allGrid, apps);
    }

    private Set<String> favorites(List<AppEntry> apps) {
        if (!prefs.getBoolean(KEY_FAVS_INIT, false)) {
            Set<String> init = new HashSet<>();
            for (AppEntry e : apps) {
                String s = (e.pkg + " " + e.label).toLowerCase(Locale.ROOT);
                for (String k : DEFAULT_FAV_KEYWORDS) {
                    if (s.contains(k)) {
                        init.add(e.pkg);
                        break;
                    }
                }
            }
            prefs.edit().putStringSet(KEY_FAVS, init).putBoolean(KEY_FAVS_INIT, true).apply();
        }
        return new HashSet<>(prefs.getStringSet(KEY_FAVS, Collections.emptySet()));
    }

    private void toggleFavorite(AppEntry e) {
        Set<String> favs = new HashSet<>(prefs.getStringSet(KEY_FAVS, Collections.emptySet()));
        boolean added;
        if (favs.contains(e.pkg)) {
            favs.remove(e.pkg);
            added = false;
        } else {
            favs.add(e.pkg);
            added = true;
        }
        prefs.edit().putStringSet(KEY_FAVS, favs).apply();
        Toast.makeText(this, (added ? "Đã ghim " : "Đã bỏ ghim ") + e.label, Toast.LENGTH_SHORT).show();
        loadApps();
    }

    private void fill(GridLayout grid, List<AppEntry> apps) {
        grid.removeAllViews();
        int tile = Ui.dp(this, 132);
        int widthPx = getResources().getDisplayMetrics().widthPixels;
        boolean landscape = widthPx >= getResources().getDisplayMetrics().heightPixels;
        int avail = landscape ? (int) (widthPx * 0.58f) : widthPx - Ui.dp(this, 56);
        grid.setColumnCount(Math.max(2, avail / (tile + Ui.dp(this, 12))));

        for (AppEntry e : apps) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            int cp = Ui.dp(this, 12);
            cell.setPadding(cp, cp, cp, cp);
            cell.setBackground(Ui.rounded(Ui.CARD, Ui.dp(this, 16)));

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(e.icon);
            int is = Ui.dp(this, 64);
            cell.addView(iv, new LinearLayout.LayoutParams(is, is));

            TextView tv = Ui.text(this, e.label, 16, Ui.TEXT);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(2);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setPadding(0, Ui.dp(this, 8), 0, 0);
            cell.addView(tv);

            cell.setOnClickListener(v -> launch(e));
            cell.setOnLongClickListener(v -> {
                toggleFavorite(e);
                return true;
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = tile;
            glp.setMargins(0, Ui.dp(this, 12), Ui.dp(this, 12), 0);
            grid.addView(cell, glp);
        }
    }

    private void launch(AppEntry e) {
        Intent li = getPackageManager().getLaunchIntentForPackage(e.pkg);
        if (li == null) {
            Toast.makeText(this, "Không mở được " + e.label, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(li);
        } catch (Throwable t) {
            Toast.makeText(this, "Không mở được " + e.label, Toast.LENGTH_SHORT).show();
        }
    }
}
