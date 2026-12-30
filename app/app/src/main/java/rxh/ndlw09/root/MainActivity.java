// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Copyright (c) 2026 软小寒
package rxh.ndlw09.root;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import rikka.shizuku.Shizuku;

/**
 * 荣耀平板 X8a (NDL-W09) 临时 root 一键 App。
 * 包名 rxh.ndlw09.root · minSdk 29 (Android 10) · targetSdk 37 (Android 17)
 */
public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 1001;
    private static final String TMP = "/data/local/tmp/";

    private static final String[] ASSETS = {
            "ksu-load", "ksu-a13.ko", "kernel-syms.txt", "ksu-restore.sh",
            "ksud", "ksu-grant", "ksu-setlabel"
    };
    private static final String[] MD5S = {
            "fa2a8f0b6bedaa5fa13bede025c49ee0",
            "a4a977867b9d9ba3a7beaeb46a128f95",
            "9a2bff3994bedc86f54f023ffc1a1831",
            "7948120c5fac7fabce15406f8a75bcce",
            "b49d0170c23978ef507378a39fe6f048",
            "445a932ec5cb889541c17681c4c85af6",
            "30dbe28701330615742ded5175166350"
    };
    private static final String EXPECT_KERNEL = "5.15.194-android13-8-gd599c0bde165";
    private static final String EXPECT_MODEL = "NDL-W09";
    private static final String MANAGER_PKG = "com.sukisu.nova";
    private static final String MANAGER_CERT_SIZE = "860";
    private static final String MANAGER_CERT_SHA256 =
            "947ae944f3de4ed4c21a7e4f7953ecf351bfa2b36239da37a34111ad29993eef";
    private static final String SOFT_RESTART_CMD =
            "su -M -c 'nohup sh -c \"/data/adb/modules/zygisksu/bin/zygiskd exit 2>/dev/null; " +
            "sleep 1; stop; sleep 5; /data/adb/ksu/bin/ksud post-fs-data; start; " +
            "/data/adb/ksu/bin/ksud services; sleep 10; /data/adb/ksu/bin/ksud boot-completed\" " +
            ">/data/local/tmp/ksu-soft.log 2>&1 &'";

    private static final int C_BG = 0xFFF4F6FB;
    private static final int C_INK = 0xFF0F172A;
    private static final int C_SUB = 0xFF64748B;
    private static final int C_LINE = 0xFFE2E8F0;
    private static final int C_BLUE = 0xFF2563EB;
    private static final int C_INDIGO = 0xFF4F46E5;
    private static final int C_GREEN = 0xFF16A34A;
    private static final int C_RED = 0xFFDC2626;
    private static final int C_AMBER = 0xFFD97706;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final StringBuffer logBuf = new StringBuffer();

    private ScrollView sv;
    private TextView pillView;
    private TextView valShizuku, valSelinux, valKsu, valBoot;
    private TextView btnAuth, btnRun, btnOpenMgr, btnRegMgr, btnSoftRestart, btnRefresh;
    private View progressCard;
    private ProgressBar progressBar;
    private TextView stepView, elapsedView, resultView;
    private TextView logView;
    private boolean busy = false;
    private boolean modelOk = false, kernOk = false;
    private long runStart = 0;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (running.get() && runStart > 0) {
                elapsedView.setText("已用时 " + ((System.currentTimeMillis() - runStart) / 1000) + " 秒");
                ui.postDelayed(this, 1000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(C_BG);
        setContentView(buildUi());
        appendLog("就绪。仅用于自有设备 NDL-W09（MagicOS 10.0.0.155）。\n");
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { Shizuku.removeRequestPermissionResultListener(permListener); } catch (Throwable ignored) {}
        bg.shutdownNow();
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private GradientDrawable round(int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private GradientDrawable grad(int c1, int c2, float radiusDp, float[] radii) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        if (radii != null) g.setCornerRadii(radii);
        else g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private View buildUi() {
        sv = new ScrollView(this);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        // Android 15+ 强制 edge-to-edge：给滚动区域加安全区 padding，避免内容被状态栏挡住
        sv.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            v.setPadding(0, top, 0, bottom);
            return insets;
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(6), dp(14), dp(18));
        sv.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---------- Hero header ----------
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        float r = dp(24);
        hero.setBackground(grad(0xFF1E1B4B, 0xFF1D4ED8, 0, new float[]{r, r, r, r, r, r, r, r}));
        hero.setPadding(dp(20), dp(18), dp(20), dp(18));
        hero.setElevation(dp(3));

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.addView(chip("CVE-2026-99491", 0x33FFFFFF, Color.WHITE));
        TextView sp = new TextView(this);
        sp.setText("  ");
        badgeRow.addView(sp);
        badgeRow.addView(chip("KernelSU LKM · 内存态", 0x33FFFFFF, Color.WHITE));
        hero.addView(badgeRow);

        TextView title = new TextView(this);
        title.setText("临时root");
        title.setTextColor(Color.WHITE);
        title.setTextSize(27);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(10);
        hero.addView(title, tlp);

        TextView sub = new TextView(this);
        sub.setText("HONOR Pad X8a · NDL-W09 · MagicOS 10.0.0.155\n内核 5.15.194-android13-8-gd599c0bde165");
        sub.setTextColor(0xFFDBEAFE);
        sub.setTextSize(11.5f);
        sub.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        hero.addView(sub, slp);

        pillView = new TextView(this);
        pillView.setText("检测中…");
        pillView.setTextColor(Color.WHITE);
        pillView.setTextSize(12);
        pillView.setTypeface(Typeface.DEFAULT_BOLD);
        pillView.setPadding(dp(12), dp(5), dp(12), dp(5));
        pillView.setBackground(round(0x33FFFFFF, 100, 0x66FFFFFF, 1));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(12);
        hero.addView(pillView, plp);
        root.addView(hero);

        // ---------- Status card ----------
        LinearLayout statusCard = card();
        LinearLayout stHead = new LinearLayout(this);
        stHead.setOrientation(LinearLayout.HORIZONTAL);
        stHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView stTitle = cardTitle("设备状态");
        stHead.addView(stTitle, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnRefresh = new TextView(this);
        btnRefresh.setText("↻ 刷新");
        btnRefresh.setTextColor(C_BLUE);
        btnRefresh.setTextSize(12.5f);
        btnRefresh.setTypeface(Typeface.DEFAULT_BOLD);
        btnRefresh.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnRefresh.setOnClickListener(v -> refreshStatus());
        stHead.addView(btnRefresh);
        statusCard.addView(stHead);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(tile("Shizuku", valShizuku = valueText()), weight(1));
        row1.addView(space(dp(8)));
        row1.addView(tile("SELinux", valSelinux = valueText()), weight(1));
        LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r1lp.topMargin = dp(10);
        statusCard.addView(row1, r1lp);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(tile("KernelSU", valKsu = valueText()), weight(1));
        row2.addView(space(dp(8)));
        row2.addView(tile("本次开机", valBoot = valueText()), weight(1));
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = dp(8);
        statusCard.addView(row2, r2lp);
        root.addView(statusCard);

        // ---------- Actions card ----------
        LinearLayout actCard = card();
        actCard.addView(cardTitle("操作"));

        btnRun = new TextView(this);
        btnRun.setText("② 一键获取临时 Root\n本次开机仅一次 · 失败请重启后再点");
        btnRun.setTextColor(Color.WHITE);
        btnRun.setTextSize(16);
        btnRun.setTypeface(Typeface.DEFAULT_BOLD);
        btnRun.setLineSpacing(dp(3), 1f);
        btnRun.setGravity(Gravity.CENTER_VERTICAL);
        btnRun.setPadding(dp(18), dp(13), dp(18), dp(13));
        btnRun.setBackground(grad(0xFF2563EB, 0xFF4F46E5, 16, null));
        btnRun.setElevation(dp(2));
        btnRun.setClickable(true);
        btnRun.setOnClickListener(v -> confirmRun());
        LinearLayout.LayoutParams runlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        runlp.topMargin = dp(12);
        actCard.addView(btnRun, runlp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnAuth = outlineButton("① 授权 Shizuku");
        btnAuth.setOnClickListener(v -> ensureShizuku(true));
        btnOpenMgr = outlineButton("③ 打开管理器");
        btnOpenMgr.setOnClickListener(v -> openManager());
        btnRow.addView(btnAuth, weight(1));
        btnRow.addView(space(dp(8)));
        btnRow.addView(btnOpenMgr, weight(1));
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = dp(10);
        actCard.addView(btnRow, brlp);

        // 独立按钮：只在用户需要时点；不自动改 /data/adb/ksu 配置
        btnRegMgr = outlineButton("④ 登记管理器（管理器显示「未安装」时点）");
        btnRegMgr.setOnClickListener(v -> registerManager());
        LinearLayout.LayoutParams reglp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        reglp.topMargin = dp(8);
        actCard.addView(btnRegMgr, reglp);

        btnSoftRestart = outlineButton("⑤ 软重启（保留 Root · 不要用管理器自带软重启）");
        btnSoftRestart.setOnClickListener(v -> confirmSoftRestart());
        LinearLayout.LayoutParams softlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        softlp.topMargin = dp(8);
        actCard.addView(btnSoftRestart, softlp);

        TextView tip = new TextView(this);
        tip.setText("先用 Shizuku App 启动服务（无线调试 / 本地 adb），再点 ① 授权；全程不联网、不依赖远程 adb。\n" +
                "若 ③ 打开管理器后显示「未安装」，点 ④ 登记管理器，再强行停止并重新打开管理器。\n" +
                "需要软重启请点 ⑤；不要使用 SukiSU 管理器自带的软重启（本机型会导致启动失败 / 绿屏）。");
        tip.setTextSize(11);
        tip.setTextColor(C_SUB);
        tip.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams tiplp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tiplp.topMargin = dp(10);
        actCard.addView(tip, tiplp);
        root.addView(actCard);

        // ---------- Progress card ----------
        LinearLayout pc = card();
        progressCard = pc;
        pc.setVisibility(View.GONE);
        LinearLayout progHead = new LinearLayout(this);
        progHead.setOrientation(LinearLayout.HORIZONTAL);
        progHead.setGravity(Gravity.CENTER_VERTICAL);
        progHead.addView(cardTitle("执行进度"), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        elapsedView = new TextView(this);
        elapsedView.setText("已用时 0 秒");
        elapsedView.setTextSize(12);
        elapsedView.setTextColor(C_SUB);
        progHead.addView(elapsedView);
        pc.addView(progHead);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(true);
        progressBar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(C_BLUE));
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        pblp.topMargin = dp(10);
        pc.addView(progressBar, pblp);

        stepView = new TextView(this);
        stepView.setText("准备中…");
        stepView.setTextColor(C_INK);
        stepView.setTextSize(13);
        stepView.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svlp.topMargin = dp(8);
        pc.addView(stepView, svlp);

        resultView = new TextView(this);
        resultView.setVisibility(View.GONE);
        resultView.setTextSize(13);
        resultView.setTypeface(Typeface.DEFAULT_BOLD);
        resultView.setPadding(dp(12), dp(10), dp(12), dp(10));
        resultView.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams rvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rvlp.topMargin = dp(10);
        pc.addView(resultView, rvlp);
        root.addView(pc);

        // ---------- Log card ----------
        LinearLayout logCard = card();
        LinearLayout logHead = new LinearLayout(this);
        logHead.setOrientation(LinearLayout.HORIZONTAL);
        logHead.setGravity(Gravity.CENTER_VERTICAL);
        logHead.addView(cardTitle("运行日志"), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = new TextView(this);
        clear.setText("清空");
        clear.setTextColor(C_BLUE);
        clear.setTextSize(12.5f);
        clear.setTypeface(Typeface.DEFAULT_BOLD);
        clear.setPadding(dp(8), dp(4), dp(4), dp(4));
        clear.setOnClickListener(v -> { logBuf.setLength(0); logView.setText(""); });
        logHead.addView(clear);
        logCard.addView(logHead);

        logView = new TextView(this);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextColor(0xFFE2E8F0);
        logView.setTextSize(11);
        logView.setLineSpacing(dp(2), 1f);
        logView.setTextIsSelectable(true);
        logView.setBackground(round(0xFF0B1220, 14, 0, 0));
        logView.setPadding(dp(12), dp(12), dp(12), dp(12));
        logView.setMinHeight(dp(150));
        LinearLayout.LayoutParams lglp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lglp.topMargin = dp(10);
        logCard.addView(logView, lglp);
        root.addView(logCard);

        TextView foot = new TextView(this);
        foot.setText("风险提示：不写系统分区，不存在刷坏分区导致需要救砖；最坏情况是内核 oops 导致黑屏/重启，极端情况下可能丢失未保存数据。重启后 root 即失效。");
        foot.setTextSize(11);
        foot.setTextColor(C_SUB);
        foot.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(12);
        root.addView(foot, flp);

        return sv;
    }

    private LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    private View space(int px) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(px, 1));
        return v;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(Color.WHITE, 20, C_LINE, 1));
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView chip(String s, int bg, int fg) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(10.5f);
        t.setTextColor(fg);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(8), dp(3), dp(8), dp(3));
        t.setBackground(round(bg, 100, 0, 0));
        return t;
    }

    private TextView cardTitle(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(C_INK);
        t.setTextSize(14.5f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }

    private TextView valueText() {
        TextView t = new TextView(this);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(C_INK);
        return t;
    }

    private LinearLayout tile(String label, TextView value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(0xFFF8FAFC, 12, 0, 0));
        box.setPadding(dp(12), dp(9), dp(12), dp(9));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(10.5f);
        l.setTextColor(C_SUB);
        box.addView(l);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(2);
        box.addView(value, vlp);
        return box;
    }

    private TextView outlineButton(String text) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(C_BLUE);
        b.setTextSize(13.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(12), dp(8), dp(12));
        b.setBackground(round(0xFFF8FAFC, 12, 0xFFCBD5E1, 1));
        b.setClickable(true);
        return b;
    }

    private void appendLog(String s) {
        ui.post(() -> {
            logBuf.append(s);
            if (logBuf.length() > 80000) logBuf.delete(0, logBuf.length() - 60000);
            logView.setText(logBuf.toString());
        });
    }

    private void toast(String s) {
        ui.post(() -> Toast.makeText(this, s, Toast.LENGTH_LONG).show());
    }

    private void setPill(String text, int color) {
        ui.post(() -> {
            pillView.setText(text);
            pillView.setBackground(round(color, 100, 0, 0));
        });
    }

    private void setStep(String s) {
        ui.post(() -> stepView.setText(s));
    }

    private void showResult(boolean ok, String msg) {
        ui.post(() -> {
            resultView.setVisibility(View.VISIBLE);
            resultView.setText(msg);
            if (ok) {
                resultView.setTextColor(0xFF166534);
                resultView.setBackground(round(0xFFDCFCE7, 12, 0xFF86EFAC, 1));
                setPill("临时 Root 已生效", C_GREEN);
            } else {
                resultView.setTextColor(0xFF991B1B);
                resultView.setBackground(round(0xFFFEE2E2, 12, 0xFFFCA5A5, 1));
                setPill("本次未成功 · 请重启后再试", C_RED);
            }
        });
    }

    // ---------------- Shizuku ----------------

    private final Shizuku.OnRequestPermissionResultListener permListener =
            (requestCode, grantResult) -> {
                if (requestCode == REQ_SHIZUKU) {
                    appendLog(grantResult == PackageManager.PERMISSION_GRANTED
                            ? "[+] Shizuku 已授权\n" : "[-] Shizuku 授权被拒绝\n");
                    refreshStatus();
                }
            };

    private boolean shizukuReady() {
        try { return Shizuku.pingBinder(); } catch (Throwable t) { return false; }
    }

    private boolean shizukuGranted() {
        if (!shizukuReady()) return false;
        try { return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    private void ensureShizuku(boolean interactive) {
        if (!shizukuReady()) {
            appendLog("[-] Shizuku 未运行（pingBinder 失败）。\n" +
                    "    请先启动 Shizuku：\n" +
                    "    · Android 11+：设置 → 开发者选项 → 无线调试 → 配对，在 Shizuku App 里启动\n" +
                    "    · Android 10：电脑本地 adb 执行一次 Shizuku 的 start.sh\n");
            if (interactive) toast("请先启动 Shizuku");
            ui.post(() -> { valShizuku.setText("未运行"); valShizuku.setTextColor(C_AMBER); });
            setPill("等待 Shizuku", C_AMBER);
            return;
        }
        if (shizukuGranted()) {
            appendLog("[+] Shizuku 在运行且已授权\n");
            refreshStatus();
            return;
        }
        if (interactive) {
            try {
                Shizuku.addRequestPermissionResultListener(permListener);
                Shizuku.requestPermission(REQ_SHIZUKU);
            } catch (Throwable t) {
                appendLog("[-] 请求 Shizuku 授权失败: " + t + "\n");
            }
        }
    }

    private void refreshStatus() {
        if (busy) return;
        modelOk = EXPECT_MODEL.equalsIgnoreCase(String.valueOf(android.os.Build.MODEL).replace('_', '-'));
        kernOk = System.getProperty("os.version", "").contains(EXPECT_KERNEL);
        boolean ready = shizukuReady();
        boolean granted = shizukuGranted();
        ui.post(() -> {
            valShizuku.setText(ready ? (granted ? "已授权" : "未授权") : "未运行");
            valShizuku.setTextColor(ready && granted ? C_GREEN : C_AMBER);
            valSelinux.setText("…");
            valKsu.setText("…");
            valBoot.setText("…");
        });

        if (!ready) { setPill("等待 Shizuku", C_AMBER); return; }
        if (!granted) { setPill("等待 Shizuku 授权", C_AMBER); ensureShizuku(false); return; }

        bg.execute(() -> {
            try {
                String bootId = runSimple("cat /proc/sys/kernel/random/boot_id").trim();
                String guard = runSimple("ls " + TMP + ".ksu_tried_" + bootId + " 2>/dev/null").trim();
                String enf = runSimple("getenforce").trim();
                String ksu = runSimple("grep -q '^kernelsu ' /proc/modules && echo loaded || echo none").trim();
                String suOk = runSimple("timeout 3 /system/bin/su -c id 2>/dev/null | head -1").trim();
                boolean loaded = ksu.contains("loaded");
                boolean su = suOk.contains("uid=0");
                final boolean fHasGuard = !guard.isEmpty();
                ui.post(() -> {
                    valShizuku.setText("已授权");
                    valShizuku.setTextColor(C_GREEN);
                    valSelinux.setText(enf);
                    valSelinux.setTextColor("Enforcing".equalsIgnoreCase(enf) ? C_GREEN : C_AMBER);
                    valKsu.setText(loaded ? (su ? "已加载 · su 可用" : "已加载") : "未加载");
                    valKsu.setTextColor(loaded ? C_GREEN : C_SUB);
                    valBoot.setText(fHasGuard ? "已尝试 · 请重启" : (loaded ? "已加载" : "可尝试"));
                    valBoot.setTextColor(fHasGuard ? C_AMBER : (loaded ? C_GREEN : C_BLUE));
                    if (su) setPill("临时 Root 已生效", C_GREEN);
                    else if (loaded) setPill("KernelSU 已加载", C_BLUE);
                    else if (fHasGuard) setPill("本次开机已尝试 · 请重启", C_AMBER);
                    else if (!modelOk || !kernOk) setPill("设备/内核不匹配", C_RED);
                    else setPill("就绪 · 可一键获取 Root", C_GREEN);
                    if (!modelOk || !kernOk) {
                        appendLog("[!] 机型或内核版本不匹配：当前 " + android.os.Build.MODEL
                                + " / " + System.getProperty("os.version") + "\n");
                    }
                });
            } catch (Throwable t) {
                appendLog("[!] 刷新状态失败: " + t + "\n");
            }
        });
    }

    // ---------------- shell (Shizuku) ----------------

    /** Shizuku.newProcess 在 13.1.5 里是 private，按其内部实现反射调用。 */
    private static Process newProcess(String[] cmd) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess",
                String[].class, String[].class, String.class);
        m.setAccessible(true);
        return (Process) m.invoke(null, cmd, null, null);
    }

    private static final class CmdResult {
        int code;
        String out;
    }

    private String runSimple(String cmd) throws Exception {
        return exec(new String[]{"sh", "-c", cmd}, null, 15000).out;
    }

    private CmdResult exec(String[] argv, byte[] stdin, long timeoutMs) throws Exception {
        if (!shizukuReady() || !shizukuGranted()) throw new IOException("Shizuku 未就绪或未授权");
        Process p = newProcess(argv);
        try (OutputStream os = p.getOutputStream()) {
            if (stdin != null) os.write(stdin);
        } catch (Throwable ignored) {}
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        InputStream is = p.getInputStream();
        byte[] buf = new byte[8192];
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (true) {
            try {
                if (is.available() > 0) {
                    int n = is.read(buf);
                    if (n < 0) break;
                    bos.write(buf, 0, n);
                } else {
                    boolean exited = false;
                    try { p.exitValue(); exited = true; } catch (Throwable alive) {}
                    if (exited) {
                        while (is.available() > 0) {
                            int k = is.read(buf);
                            if (k < 0) break;
                            bos.write(buf, 0, k);
                        }
                        break;
                    }
                    if (System.currentTimeMillis() > deadline) {
                        try { p.destroy(); } catch (Throwable ignored) {}
                        break;
                    }
                    Thread.sleep(20);
                }
            } catch (IOException e) { break; }
        }
        int code = -1;
        try { code = p.waitFor(); } catch (Throwable ignored) {}
        CmdResult r = new CmdResult();
        r.code = code;
        r.out = bos.toString("UTF-8");
        return r;
    }

    private final StringBuilder lastExecOut = new StringBuilder();

    private int execStreaming(String cmd) throws Exception {
        lastExecOut.setLength(0);
        Process p = newProcess(new String[]{"sh", "-c", cmd});
        try { p.getOutputStream().close(); } catch (Throwable ignored) {}
        InputStream is = p.getInputStream();
        byte[] buf = new byte[1024];
        StringBuilder cur = new StringBuilder();
        int n;
        while ((n = is.read(buf)) > 0) {
            cur.append(new String(buf, 0, n, StandardCharsets.UTF_8));
            int idx;
            while ((idx = cur.indexOf("\n")) >= 0) {
                String line = cur.substring(0, idx + 1);
                appendLog(line);
                lastExecOut.append(line);
                cur.delete(0, idx + 1);
            }
        }
        if (cur.length() > 0) { appendLog(cur.toString() + "\n"); lastExecOut.append(cur).append("\n"); }
        int code = -1;
        try { code = p.waitFor(); } catch (Throwable ignored) {}
        return code;
    }

    private String md5Of(String path) throws Exception {
        return runSimple("md5sum " + path + " 2>/dev/null").trim();
    }

    private void deployAsset(String name, int idx) throws Exception {
        setStep("正在部署文件 (" + (idx + 1) + "/" + ASSETS.length + ")：" + name);
        appendLog("[*] 部署 " + name + " ...\n");
        File local = new File(getCacheDir(), name);
        try (InputStream in = getAssets().open(name);
             FileOutputStream out = new FileOutputStream(local)) {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        }
        boolean ok = false;
        try {
            byte[] data = readAll(local);
            exec(new String[]{"sh", "-c", "cat > " + TMP + name}, data, 90000);
            ok = md5Of(TMP + name).startsWith(MD5S[idx]);
            if (!ok) appendLog("[!] stdin 写入校验不符，改用 base64 分块写入\n");
        } catch (Throwable t) {
            appendLog("[!] stdin 写入异常(" + t + ")，改用 base64 分块写入\n");
        }
        if (!ok) {
            byte[] data = readAll(local);
            String b64 = android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
            int chunk = 60000;
            runSimple("rm -f " + TMP + name);
            for (int off = 0; off < b64.length(); off += chunk) {
                String part = b64.substring(off, Math.min(b64.length(), off + chunk));
                exec(new String[]{"sh", "-c",
                        "echo '" + part + "' | base64 -d >> " + TMP + name}, null, 60000);
            }
            ok = md5Of(TMP + name).startsWith(MD5S[idx]);
        }
        if (!ok) throw new IOException("部署校验失败: " + name + " md5=" + md5Of(TMP + name));
        appendLog("[+] " + name + " 校验通过\n");
    }

    private static byte[] readAll(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) bos.write(b, 0, n);
            return bos.toByteArray();
        }
    }

    // ---------------- run ----------------

    private void confirmRun() {
        if (running.get()) { toast("正在运行中，请等待"); return; }
        if (!shizukuReady() || !shizukuGranted()) {
            appendLog("[-] 请先点 ① 授权 Shizuku\n");
            ensureShizuku(true);
            return;
        }
        if (!modelOk || !kernOk) {
            new AlertDialog.Builder(this)
                    .setTitle("机型 / 内核不匹配")
                    .setMessage("本 App 只适配 " + EXPECT_MODEL + " / " + EXPECT_KERNEL +
                            "。\n当前：" + android.os.Build.MODEL + " / " + System.getProperty("os.version") +
                            "\n强行运行可能重启或损坏数据。仍要继续吗？")
                    .setPositiveButton("仍然运行", (d, w) -> doRun())
                    .setNegativeButton("取消", null).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("确认获取临时 Root？")
                .setMessage("1. 同一次开机只允许尝试一次；失败后请重启再试。\n" +
                        "2. 全程保持 SELinux Enforcing，通过 AVC 节点放行模块加载，不写 selinux_state。\n" +
                        "3. 不写任何系统分区，重启后 root 失效。")
                .setPositiveButton("开始", (d, w) -> doRun())
                .setNegativeButton("取消", null).show();
    }

    private void doRun() {
        if (!running.compareAndSet(false, true)) return;
        busy = true;
        runStart = System.currentTimeMillis();
        progressCard.setVisibility(View.VISIBLE);
        resultView.setVisibility(View.GONE);
        btnRun.setAlpha(0.5f);
        setStep("正在连接 Shizuku…");
        elapsedView.setText("已用时 0 秒");
        setPill("正在运行…", C_BLUE);
        ui.post(ticker);

        bg.execute(() -> {
            boolean ok = false;
            String failReason = "";
            try {
                appendLog("\n========== 开始 ==========\n");
                setStep("检查本次开机是否已尝试…");
                String bootId = runSimple("cat /proc/sys/kernel/random/boot_id").trim();
                String guard = runSimple("ls " + TMP + ".ksu_tried_" + bootId + " 2>/dev/null").trim();
                if (!guard.isEmpty()) {
                    failReason = "本次开机已经尝试过（同一 boot 重复触发 UAF 容易 panic），请重启后再试。";
                    appendLog("[-] " + failReason + "\n");
                    setStep("已中止：本次开机已尝试过");
                    showResult(false, "未执行：本次开机已经尝试过，请重启设备后再点。");
                    return;
                }
                runSimple("mkdir -p " + TMP + "catch && chmod 777 " + TMP + "catch");
                for (int i = 0; i < ASSETS.length; i++) deployAsset(ASSETS[i], i);
                runSimple("chmod 755 " + TMP + "ksu-load " + TMP + "ksu-restore.sh " +
                        TMP + "ksud " + TMP + "ksu-grant " + TMP + "ksu-setlabel; sync");

                setStep("正在执行提权与加载模块（最长约 45 秒，请勿退出）…");
                appendLog("[*] 执行 " + TMP + "ksu-restore.sh ...\n");
                int code = execStreaming("sh " + TMP + "ksu-restore.sh");
                appendLog("[*] 脚本退出码=" + code + "\n");
                if (code == 0) {
                    ok = true;
                    setStep("完成：临时 Root 已就绪（本次开机有效）");
                    showResult(true, "成功：uid=0 / u:r:ksu:s0，临时 Root 已生效。\n现在可以点「③ 打开管理器」；若管理器显示未安装，点「④ 登记管理器」。");
                    appendLog("[+] 成功：临时 Root 已就绪。\n");
                } else {
                    String detail = "";
                    boolean took = false;
                    for (String line : lastExecOut.toString().split("\n")) {
                        if (line.contains("失败原因：")) { detail = line.substring(line.indexOf("失败原因：") + 5).trim(); took = true; break; }
                        if (line.contains("已经尝试过加载")) { detail = "本次开机已经尝试过，请重启设备后再试。"; took = true; break; }
                    }
                    String head = code == 2 || !took ? "未加载" : "本次尝试未成功";
                    failReason = (detail.isEmpty() ? ("模块未加载或 su 不可用（退出码 " + code + "）") : detail);
                    setStep("失败：" + failReason);
                    showResult(false, (took ? "失败：" : "失败（退出码 " + code + "）：") + failReason +
                            "\n本次开机不要再点②（再触发 UAF 可能 panic），重启后再试一次。");
                    appendLog("[-] 失败：" + failReason + "（退出码 " + code + "）\n");
                }
            } catch (Throwable t) {
                failReason = String.valueOf(t);
                setStep("异常：" + t);
                showResult(false, "异常：" + t);
                appendLog("[-] 异常: " + t + "\n");
            } finally {
                final boolean fOk = ok;
                final String fReason = failReason;
                running.set(false);
                busy = false;
                ui.post(() -> {
                    btnRun.setAlpha(1f);
                    progressBar.setVisibility(View.GONE);
                    if (fOk) {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("✅ 成功")
                                .setMessage("临时 Root 已就绪（uid=0 / u:r:ksu:s0）。\n点「③ 打开管理器」；若显示未安装，点「④ 登记管理器」。")
                                .setPositiveButton("知道了", null).show();
                    } else {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("❌ 本次未成功")
                                .setMessage(TextUtils.isEmpty(fReason) ? "详见日志" : fReason)
                                .setPositiveButton("知道了", null).show();
                    }
                });
                refreshStatus();
                ui.postDelayed(() -> refreshStatus(), 800);
            }
        });
    }

    /**
     * 独立按钮：把 SukiSU 管理器登记为动态管理器。
     * 只在用户主动点击时执行，不写入任何分区/模块，只改 /data/adb/ksu/.dynamic_managers。
     */
    private void registerManager() {
        if (running.get()) { toast("正在运行中，请等待"); return; }
        if (!shizukuReady() || !shizukuGranted()) {
            appendLog("[-] 请先点 ① 授权 Shizuku\n");
            ensureShizuku(true);
            return;
        }
        if (!running.compareAndSet(false, true)) return;
        btnRegMgr.setAlpha(0.5f);
        appendLog("\n========== 登记管理器 ==========\n");

        bg.execute(() -> {
            boolean ok = false;
            String out = "";
            try {
                String su = runSimple("timeout 3 /system/bin/su -c id 2>/dev/null | head -1").trim();
                if (!su.contains("uid=0")) {
                    appendLog("[-] su 不可用：" + su + "\n");
                    toast("请先点 ② 获取临时 Root，再点 ④ 登记管理器");
                    return;
                }
                String o1 = runSimple("timeout 5 /system/bin/su -c '/data/adb/ksud manager set-enabled true' 2>&1").trim();
                String o2 = runSimple("timeout 5 /system/bin/su -c '/data/adb/ksud manager add " +
                        MANAGER_PKG + " " + MANAGER_CERT_SIZE + " " + MANAGER_CERT_SHA256 + "' 2>&1").trim();
                String o3 = runSimple("timeout 5 /system/bin/su -c '/data/adb/ksud manager list' 2>&1").trim();
                out = ("set-enabled: " + o1 + "\nadd: " + o2 + "\nlist: " + o3).trim();
                appendLog(out + "\n");
                ok = o3.contains(MANAGER_PKG) && o3.contains("enabled: true");
                if (ok) {
                    runSimple("am force-stop " + MANAGER_PKG);
                    appendLog("[+] 已登记 " + MANAGER_PKG + "，已结束管理器进程，请重新打开。\n");
                } else {
                    appendLog("[-] 登记失败，请检查上面的输出。\n");
                }
            } catch (Throwable t) {
                appendLog("[-] 异常: " + t + "\n");
                out = String.valueOf(t);
            } finally {
                final boolean fOk = ok;
                final String fOut = out;
                running.set(false);
                ui.post(() -> {
                    btnRegMgr.setAlpha(1f);
                    if (fOk) {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("✅ 已登记管理器")
                                .setMessage("已登记 " + MANAGER_PKG + "。\n请点「③ 打开管理器」；正常会显示「工作中 / 越狱模式」。")
                                .setPositiveButton("知道了", null).show();
                    } else {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("登记未成功")
                                .setMessage(TextUtils.isEmpty(fOut) ? "详见日志" : fOut)
                                .setPositiveButton("知道了", null).show();
                    }
                });
            }
        });
    }


    /** 独立按钮：只重启 Android 用户态，保留内核模块。 */
    private void confirmSoftRestart() {
        if (running.get()) { toast("正在运行中，请等待"); return; }
        if (!shizukuReady() || !shizukuGranted()) {
            appendLog("[-] 请先点 ① 授权 Shizuku\n");
            ensureShizuku(true);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("确认软重启？")
                .setMessage("只重启 Android 用户态并保留内核模块。\n\n" +
                        "当前 Root 已经生效时直接执行，不需要再点 ②。\n" +
                        "不要使用 SukiSU 管理器自带的软重启，本机型会导致启动失败 / 绿屏。\n" +
                        "执行后设备会短暂断连，请等待十几秒。日志：/data/local/tmp/ksu-soft.log")
                .setPositiveButton("软重启", (d, w) -> doSoftRestart())
                .setNegativeButton("取消", null).show();
    }

    private void doSoftRestart() {
        if (!running.compareAndSet(false, true)) return;
        btnSoftRestart.setAlpha(0.5f);
        appendLog("\n========== 软重启 ==========\n");
        bg.execute(() -> {
            boolean ok = false;
            String out = "";
            try {
                // 不再先执行 `su -c id` 探测：Root 已经生效时，这个额外探测也可能
                // 被管理器授权弹窗拖过 3 秒，被误判成“没有 Root”并把人赶回 ②。
                // 直接执行软重启命令，由 su 自己判断当前是否已授权。
                CmdResult r = exec(new String[]{"sh", "-c", "(" + SOFT_RESTART_CMD + ") 2>&1"},
                        null, 30000);
                out = r.out.trim();
                if (r.code == 0 && !out.contains("Permission denied")
                        && !out.contains("not allowed")) {
                    ok = true;
                    appendLog("[+] 已发送软重启请求，等待系统恢复。\n" +
                            (out.isEmpty() ? "" : out + "\n"));
                } else {
                    appendLog("[-] 软重启命令失败（退出码 " + r.code + "）：" + out + "\n");
                }
            } catch (Throwable t) {
                appendLog("[-] 软重启异常: " + t + "\n");
                out = String.valueOf(t);
            } finally {
                final boolean fOk = ok;
                final String fOut = out;
                running.set(false);
                ui.post(() -> {
                    btnSoftRestart.setAlpha(1f);
                    if (fOk) {
                        toast("已发送软重启请求，等待系统恢复");
                    } else {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("软重启未执行")
                                .setMessage(TextUtils.isEmpty(fOut) ? "详见日志" : fOut)
                                .setPositiveButton("知道了", null).show();
                    }
                });
            }
        });
    }

    private void openManager() {
        String[] pkgs = {"com.sukisu.nova", "com.sukisu.ultra", "me.weishu.kernelsu",
                "com.rifsxd.ksunext", "com.rifsxd.ksu", "com.sukisu"};
        for (String p : pkgs) {
            try {
                Intent it = getPackageManager().getLaunchIntentForPackage(p);
                if (it != null) { startActivity(it); return; }
            } catch (Throwable ignored) {}
        }
        toast("未找到管理器，请先安装 SukiSU-Nova v3.0.0 APK");
    }
}