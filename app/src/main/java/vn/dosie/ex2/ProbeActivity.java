package vn.dosie.ex2;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Man hinh "Do xe": doc moi thong so xe cho phep, hien len va luu thanh file de gui lai.
 * Chi doc, khong dieu khien bat ky chuc nang nao cua xe.
 */
public class ProbeActivity extends Activity {

    private static final int REQ_PERMS = 7;

    private TextView status;
    private TextView output;
    private Button runBtn;
    private Button shareBtn;
    private String lastReport;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = Ui.dp(this, 24);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Button back = Ui.button(this, "‹ Quay lại", false);
        back.setOnClickListener(v -> finish());
        runBtn = Ui.button(this, "Bắt đầu dò", true);
        runBtn.setOnClickListener(v -> start());
        shareBtn = Ui.button(this, "Gửi file", false);
        shareBtn.setEnabled(false);
        shareBtn.setOnClickListener(v -> share());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 12);
        bar.addView(back, lp);
        bar.addView(runBtn, new LinearLayout.LayoutParams(lp));
        bar.addView(shareBtn, new LinearLayout.LayoutParams(lp));
        root.addView(bar);

        status = Ui.text(this,
                "Dò toàn bộ thông số xe cho phép đọc (pin, lốp, tốc độ, điều hoà...) và lưu thành file.\n"
                        + "Chỉ ĐỌC, không điều khiển gì. Cắm USB trước nếu muốn lưu file ra USB.",
                18, Ui.MUTED);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 16);
        slp.bottomMargin = Ui.dp(this, 12);
        root.addView(status, slp);

        output = Ui.text(this, "", 14, Ui.TEXT);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true);
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.addView(output);
        ScrollView sv = new ScrollView(this);
        sv.setBackground(Ui.rounded(Ui.CARD, Ui.dp(this, 14)));
        int ip = Ui.dp(this, 16);
        sv.setPadding(ip, ip, ip, ip);
        sv.addView(h);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void start() {
        String[] missing = missingPermissions();
        if (missing.length > 0) {
            requestPermissions(missing, REQ_PERMS);
        } else {
            runProbe();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_PERMS) {
            // Quyen nao bi tu choi thi van do tiep, muc do se bao loi tuong ung.
            runProbe();
        }
    }

    private String[] missingPermissions() {
        List<String> out = new ArrayList<>();
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS);
            if (pi.requestedPermissions != null) {
                for (String p : pi.requestedPermissions) {
                    if (p.startsWith("android.car.permission.")
                            && checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                        out.add(p);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out.toArray(new String[0]);
    }

    private void runProbe() {
        runBtn.setEnabled(false);
        shareBtn.setEnabled(false);
        status.setText("Đang dò... (có thể mất 10–30 giây)");
        output.setText("");
        new Thread(() -> {
            String report;
            List<String> saved;
            int props = 0;
            try {
                CarProbe.Result car = CarProbe.run(getApplicationContext());
                props = car.properties.size();
                report = Report.build(getApplicationContext(), car);
                saved = Report.save(getApplicationContext(), report);
            } catch (Throwable t) {
                report = "Lỗi khi dò: " + CarProbe.describe(t);
                saved = new ArrayList<>();
            }
            final String fr = report;
            final List<String> fs = saved;
            final int fp = props;
            main.post(() -> {
                lastReport = fr;
                output.setText(fr);
                StringBuilder s = new StringBuilder();
                s.append("Xong. Tìm thấy ").append(fp).append(" thông số xe.\n");
                if (fs.isEmpty()) {
                    s.append("Chưa lưu được file. Bấm \"Gửi file\" để chia sẻ, hoặc chụp màn hình.");
                } else {
                    s.append("Đã lưu:\n");
                    for (String p : fs) {
                        s.append("  • ").append(p).append('\n');
                    }
                    s.append("File trên USB nằm trong thư mục Android/data/vn.dosie.ex2/files");
                }
                status.setText(s.toString());
                runBtn.setEnabled(true);
                runBtn.setText("Dò lại");
                shareBtn.setEnabled(true);
            });
        }, "probe").start();
    }

    private void share() {
        if (lastReport == null) {
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "EX2 Lab - báo cáo dò xe");
        // Gioi han kich thuoc de khong vuot gioi han Binder khi chia se.
        String body = lastReport.length() > 90_000 ? lastReport.substring(0, 90_000) + "\n...(đã cắt, xem file đầy đủ)" : lastReport;
        send.putExtra(Intent.EXTRA_TEXT, body);
        try {
            startActivity(Intent.createChooser(send, "Gửi báo cáo"));
        } catch (Throwable t) {
            status.setText("Xe không có ứng dụng nào nhận chia sẻ. Hãy lấy file đã lưu hoặc chụp màn hình.");
        }
    }
}
