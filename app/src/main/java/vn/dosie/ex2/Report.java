package vn.dosie.ex2;

import android.content.ContentValues;
import android.content.Context;
import android.content.pm.FeatureInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.DisplayMetrics;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Gom toan bo thong tin do duoc thanh mot bao cao van ban de gui lai. */
final class Report {

    /** Goi co ten nhu the nay duoc liet ke chi tiet (dich vu, provider, quyen tu dinh nghia). */
    private static final Pattern INTERESTING_PKG = Pattern.compile(
            "(?i).*(ecarx|geely|flyme|meizu|zeekr|lynk|car|vehicle|hvac|climate|vhal|avas|camera|avm|tbox|ota).*");

    /** Khoa getprop co the chua ma dinh danh rieng cua xe: che bot truoc khi in. */
    private static final Pattern SENSITIVE_KEY = Pattern.compile("(?i).*(vin|serial|imei|iccid|meid|sn\\b|mac).*");

    private Report() {
    }

    static String build(Context ctx, CarProbe.Result car) {
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("EX2 Lab - bao cao do xe\n");
        sb.append("Thoi diem: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date())).append('\n');
        sb.append("Phien ban app: ").append(BuildConfigShim.version(ctx)).append("\n\n");

        section(sb, "1. THIET BI");
        sb.append("Hang/Model: ").append(Build.MANUFACTURER).append(" / ").append(Build.MODEL)
                .append(" / ").append(Build.PRODUCT).append(" / ").append(Build.DEVICE).append('\n');
        sb.append("Board/Hardware: ").append(Build.BOARD).append(" / ").append(Build.HARDWARE).append('\n');
        sb.append("Android: ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Ban dung (display): ").append(Build.DISPLAY).append('\n');
        sb.append("Fingerprint: ").append(Build.FINGERPRINT).append('\n');
        sb.append("Ban va bao mat: ").append(Build.VERSION.SECURITY_PATCH).append('\n');
        sb.append("ABI: ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append('\n');
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        sb.append("Man hinh: ").append(dm.widthPixels).append("x").append(dm.heightPixels)
                .append(" @ ").append(dm.densityDpi).append("dpi\n");
        PackageManager pm = ctx.getPackageManager();
        sb.append("FEATURE_AUTOMOTIVE: ").append(pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)).append("\n\n");

        section(sb, "2. DICH VU XE (android.car)");
        sb.append("Co thu vien: ").append(car.libraryPresent).append('\n');
        sb.append("Ket noi duoc: ").append(car.connected).append('\n');
        if (car.error != null) {
            sb.append("Loi: ").append(car.error).append('\n');
        }
        for (String m : car.managers) {
            sb.append("  ").append(m).append('\n');
        }
        if (!car.carInfo.isEmpty()) {
            sb.append("\nCarInfoManager:\n");
            for (String s : car.carInfo) {
                sb.append("  ").append(s).append('\n');
            }
        }
        sb.append('\n');

        section(sb, "3. THONG SO XE (" + car.properties.size() + " muc)");
        int readable = 0;
        int vendor = 0;
        for (CarProbe.PropertyInfo p : car.properties) {
            if (p.access != null && p.access.contains("READ")) {
                readable++;
            }
            if (p.vendor) {
                vendor++;
            }
        }
        sb.append("Doc duoc: ").append(readable).append(" | Rieng cua hang (vendor): ").append(vendor).append('\n');
        for (CarProbe.PropertyInfo p : car.properties) {
            sb.append(String.format(Locale.ROOT, "- %s (0x%08x) %s %s %s%s\n", p.name, p.id,
                    p.access, p.changeMode, p.type, p.vendor ? " VENDOR" : ""));
            for (String v : p.values) {
                sb.append("    ").append(v).append('\n');
            }
        }
        sb.append('\n');

        section(sb, "4. THU VIEN HE THONG");
        String[] libs = pm.getSystemSharedLibraryNames();
        if (libs != null) {
            Arrays.sort(libs);
            for (String l : libs) {
                sb.append("  ").append(l).append('\n');
            }
        }
        sb.append('\n');

        section(sb, "5. TINH NANG HE THONG");
        FeatureInfo[] feats = pm.getSystemAvailableFeatures();
        List<String> fl = new ArrayList<>();
        if (feats != null) {
            for (FeatureInfo f : feats) {
                if (f.name != null) {
                    fl.add(f.name);
                }
            }
        }
        Collections.sort(fl);
        for (String f : fl) {
            sb.append("  ").append(f).append('\n');
        }
        sb.append('\n');

        appendPackages(sb, pm);
        appendCommand(sb, "7. DICH VU HE THONG (service list)", new String[]{"service", "list"}, null);
        appendCommand(sb, "8. THUOC TINH HE THONG (getprop, da che ma dinh danh)", new String[]{"getprop"}, SENSITIVE_KEY);
        return sb.toString();
    }

    private static void appendPackages(StringBuilder sb, PackageManager pm) {
        List<PackageInfo> all = pm.getInstalledPackages(0);
        List<String> names = new ArrayList<>();
        for (PackageInfo pi : all) {
            names.add(pi.packageName);
        }
        Collections.sort(names);

        section(sb, "6. UNG DUNG DA CAI (" + names.size() + ")");
        for (String n : names) {
            sb.append("  ").append(n).append('\n');
        }
        sb.append("\nChi tiet cac goi lien quan den xe:\n");
        int flags = PackageManager.GET_SERVICES | PackageManager.GET_PROVIDERS | PackageManager.GET_PERMISSIONS;
        for (String n : names) {
            if (!INTERESTING_PKG.matcher(n).matches()) {
                continue;
            }
            PackageInfo pi;
            try {
                pi = pm.getPackageInfo(n, flags);
            } catch (Throwable t) {
                sb.append("* ").append(n).append(" - loi: ").append(CarProbe.describe(t)).append('\n');
                continue;
            }
            sb.append("* ").append(n).append(" v").append(pi.versionName).append('\n');
            if (pi.services != null) {
                for (ServiceInfo s : pi.services) {
                    if (s.exported) {
                        sb.append("    service: ").append(s.name)
                                .append(s.permission != null ? " [quyen " + s.permission + "]" : "").append('\n');
                    }
                }
            }
            if (pi.providers != null) {
                for (ProviderInfo p : pi.providers) {
                    sb.append("    provider: ").append(p.authority).append(p.exported ? " (exported)" : "").append('\n');
                }
            }
            if (pi.permissions != null) {
                for (PermissionInfo p : pi.permissions) {
                    sb.append("    dinh nghia quyen: ").append(p.name).append('\n');
                }
            }
        }
        sb.append('\n');
    }

    private static void appendCommand(StringBuilder sb, String title, String[] cmd, Pattern sensitive) {
        section(sb, title);
        Process p = null;
        try {
            p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String line;
            int count = 0;
            while ((line = br.readLine()) != null && count < 3000) {
                if (sensitive != null) {
                    int colon = line.indexOf("]: [");
                    if (colon > 0 && sensitive.matcher(line.substring(0, colon)).matches()) {
                        line = line.substring(0, colon) + "]: [" + maskId(line.substring(colon + 4)) ;
                    }
                }
                sb.append("  ").append(line).append('\n');
                count++;
            }
            p.waitFor(5, TimeUnit.SECONDS);
            if (count == 0) {
                sb.append("  (khong co du lieu - co the bi he thong chan)\n");
            }
        } catch (Throwable t) {
            sb.append("  khong chay duoc: ").append(CarProbe.describe(t)).append('\n');
        } finally {
            if (p != null) {
                p.destroy();
            }
        }
        sb.append('\n');
    }

    private static void section(StringBuilder sb, String title) {
        sb.append("==== ").append(title).append(" ====\n");
    }

    /** Giu 3 ky tu cuoi, che phan con lai (VIN, serial...). */
    static String maskId(String s) {
        if (s == null) {
            return null;
        }
        String t = s.replace("]", "");
        if (t.length() <= 4) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length() - 3; i++) {
            sb.append('*');
        }
        sb.append(t.substring(t.length() - 3));
        return s.endsWith("]") ? sb + "]" : sb.toString();
    }

    /**
     * Luu bao cao: thu muc rieng cua app tren moi bo nho (ca USB neu dang cam) + thu muc Download.
     * Tra ve danh sach noi da luu.
     */
    static List<String> save(Context ctx, String text) {
        String name = "ex2-bao-cao-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".txt";
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        List<String> saved = new ArrayList<>();

        File[] dirs = ctx.getExternalFilesDirs(null);
        if (dirs != null) {
            for (File d : dirs) {
                if (d == null) {
                    continue;
                }
                try {
                    //noinspection ResultOfMethodCallIgnored
                    d.mkdirs();
                    File f = new File(d, name);
                    try (FileOutputStream os = new FileOutputStream(f)) {
                        os.write(data);
                    }
                    saved.add(f.getAbsolutePath());
                } catch (Throwable ignored) {
                }
            }
        }

        if (Build.VERSION.SDK_INT >= 29) {
            try {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                        if (os != null) {
                            os.write(data);
                            saved.add("Download/" + name);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return saved;
    }

    /** Khong dung BuildConfig (da tat mac dinh o AGP 8) - doc phien ban tu PackageManager. */
    static final class BuildConfigShim {
        static String version(Context ctx) {
            try {
                return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
            } catch (Throwable t) {
                return "?";
            }
        }
    }
}
