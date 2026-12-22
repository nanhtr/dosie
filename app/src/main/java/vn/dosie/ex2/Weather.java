package vn.dosie.ex2;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Thoi tiet hien tai tu Open-Meteo (mien phi, khong can khoa API). */
final class Weather {

    static final class Now {
        double tempC;
        String label;
    }

    private Weather() {
    }

    static Now fetch(double lat, double lon) throws Exception {
        String url = String.format(Locale.ROOT,
                "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code&timezone=auto",
                lat, lon);
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            JSONObject cur = new JSONObject(new String(bo.toByteArray(), StandardCharsets.UTF_8)).getJSONObject("current");
            Now w = new Now();
            w.tempC = cur.getDouble("temperature_2m");
            w.label = label(cur.optInt("weather_code", -1));
            return w;
        } finally {
            c.disconnect();
        }
    }

    /** Ma thoi tiet WMO -> chu tieng Viet. */
    static String label(int code) {
        if (code == 0) return "Trời quang";
        if (code <= 2) return "Ít mây";
        if (code == 3) return "Nhiều mây";
        if (code == 45 || code == 48) return "Sương mù";
        if (code >= 51 && code <= 57) return "Mưa phùn";
        if (code >= 61 && code <= 67) return "Mưa";
        if (code >= 71 && code <= 77) return "Tuyết";
        if (code >= 80 && code <= 82) return "Mưa rào";
        if (code >= 95) return "Dông";
        return "";
    }
}
