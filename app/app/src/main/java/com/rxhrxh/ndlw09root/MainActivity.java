package com.rxhrxh.ndlw09root;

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
import android.widget.LinearLayout;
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
 * 荣耀平板 X8a (NDL-W09) 临时 Root 一键 App。
 *
 * 通过 Shizuku（本地 adb / 无线调试启动的 shell 用户）把内置 assets 部署到
 * /data/local/tmp 并执行一次性 CVE-2026-99491 + KernelSU LKM 恢复脚本。
 * 不联网、不依赖公网 adb；minSdk 29（Android 10），targetSdk 37（Android 17）。
 */
public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 1001;
    private static final String TMP = "/data/local/tmp/";

    private static final String[] ASSETS = {
            "ksu-load", "ksu-a13.ko", "kernel-syms.txt", "ksu-restore.sh",
            "ksud", "ksu-grant", "ksu-setlabel"
    };
    private static final String[] MD5S = {
            "42079f0a20a2c19a38657f12a578ffef",
            "ecceb39d686bdb2592fcd0af0f8d779c",
            "9a2bff3994bedc86f54f023ffc1a1831",
            "1641b4a03dd0ac79ee5b695ab88f43d7",
            "b49d0170c23978ef507378a39fe6f048",
            "445a932ec5cb889541c17681c4c85af6",
            "30dbe28701330615742ded5175166350"
    };
    private static final String EXPECT_KERNEL = "5.15.194-gd599c0bde165";
    private static final String EXPECT_MODEL = "NDL-W09";

    private static final int C_BG = 0xFFF3F5F9;
    private static final int C_INK = 0xFF0F172A;
    private static final int C_SUB = 0xFF64748B;
    private static final int C_BLUE = 0xFF2563EB;
    private static final int C_GREEN = 0xFF16A34A;
    private static final int C_RED = 0xFFDC2626;
    private static final int C_AMBER = 0xFFD97706;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final StringBuffer logBuf = new StringBuffer();

    private TextView pillView;
    private TextView statusView;
    private TextView logView;
    private ScrollView logScroll;
    private TextView btnAuth, btnRun, btnOpenMgr, btnRefresh;
    private boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF0F172A);
        getWindow().setNavigationBarColor(C_BG);
        setContentView(buildUi());
        appendLog("已就绪。本 App 仅用于自有设备 NDL-W09（MagicOS 10.0.0.155）。\n");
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

    private GradientDrawable round(int fill, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private View buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(18);
        root.setPadding(p, p, p, p);
        sv.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---------- Header ----------
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable hg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0F172A, 0xFF1E3A8A});
        hg.setCornerRadius(dp(20));
        header.setBackground(hg);
        header.setPadding(dp(20), dp(20), dp(20), dp(18));
        header.setElevation(dp(4));

        TextView title = new TextView(this);
        title.setText("NDL-W09 临时 Root");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);

        TextView sub = new TextView(this);
        sub.setText("CVE-2026-99491 · KernelSU / SukiSU-Nova v3.0.0 LKM（内存态）\n仅限 HONOR Pad X8a · 5.15.194-android13-8-gd599c0bde165");
        sub.setTextColor(0xFFCBD5E1);
        sub.setTextSize(12);
        sub.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(6);
        header.addView(sub, slp);

        pillView = new TextView(this);
        pillView.setText("检测中…");
        pillView.setTextColor(Color.WHITE);
        pillView.setTextSize(12);
        pillView.setTypeface(Typeface.DEFAULT_BOLD);
        pillView.setPadding(dp(12), dp(5), dp(12), dp(5));
        pillView.setBackground(round(0xFF475569, 100, 0, 0));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(12);
        header.addView(pillView, plp);
        root.addView(header);

        // ---------- Card: device status ----------
        LinearLayout card1 = card();
        card1.addView(cardTitle("设备与运行环境"));

        statusView = new TextView(this);
        statusView.setTextColor(C_INK);
        statusView.setTextSize(13);
        statusView.setLineSpacing(dp(4), 1f);
        statusView.setTextIsSelectable(true);
        card1.addView(statusView, lpTop(dp(8)));

        btnRefresh = pillButton("刷新状态", 0xFFF1F5F9, C_INK);
        btnRefresh.setOnClickListener(v -> refreshStatus());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(10);
        card1.addView(btnRefresh, blp);
        root.addView(card1);

        // ---------- Card: actions ----------
        LinearLayout card2 = card();
        card2.addView(cardTitle("操作步骤"));

        btnAuth = actionButton("① 启动 / 授权 Shizuku", "本地 adb / 无线调试提供的 shell 通道",
                0xFFFFFFFF, C_BLUE, C_BLUE, true);
        btnAuth.setOnClickListener(v -> ensureShizuku(true));
        card2.addView(btnAuth, lpTop(dp(12)));

        btnRun = actionButton("② 一键获取临时 Root", "本次开机仅允许尝试一次 · 失败请重启后再点",
                0xFFFFFFFF, C_RED, C_RED, false);
        btnRun.setOnClickListener(v -> confirmRun());
        card2.addView(btnRun, lpTop(dp(10)));

        btnOpenMgr = actionButton("③ 打开 KernelSU / SukiSU 管理器", "成功后在管理器内给其他 App 授权",
                0xFFFFFFFF, C_INK, C_INK, true);
        btnOpenMgr.setOnClickListener(v -> openManager());
        card2.addView(btnOpenMgr, lpTop(dp(10)));

        TextView note = new TextView(this);
        note.setText("提示：先用 Shizuku App 启动服务（Android 11+ 可用无线调试配对，Android 10 用电脑本地 adb 启动一次），再回本页点 ①。整个过程不联网，不依赖任何远程 adb。");
        note.setTextSize(11);
        note.setTextColor(C_SUB);
        note.setLineSpacing(dp(2), 1f);
        card2.addView(note, lpTop(dp(12)));
        root.addView(card2);

        // ---------- Card: log ----------
        LinearLayout card3 = card();
        LinearLayout logHead = new LinearLayout(this);
        logHead.setOrientation(LinearLayout.HORIZONTAL);
        logHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView lt = cardTitle("运行日志");
        LinearLayout.LayoutParams ltlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        logHead.addView(lt, ltlp);
        TextView clear = new TextView(this);
        clear.setText("清空");
        clear.setTextColor(C_BLUE);
        clear.setTextSize(12);
        clear.setPadding(dp(8), dp(4), dp(4), dp(4));
        clear.setOnClickListener(v -> {
            logBuf.setLength(0);
            logView.setText("");
        });
        logHead.addView(clear);
        card3.addView(logHead);

        logScroll = new ScrollView(this);
        logScroll.setBackground(round(0xFF0B1220, 12, 0, 0));
        logScroll.setPadding(dp(12), dp(10), dp(12), dp(10));
        logScroll.setNestedScrollingEnabled(true);
        logView = new TextView(this);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextColor(0xFFE2E8F0);
        logView.setTextSize(11);
        logView.setLineSpacing(dp(2), 1f);
        logView.setTextIsSelectable(true);
        logScroll.addView(logView);
        LinearLayout.LayoutParams lslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(230));
        lslp.topMargin = dp(8);
        card3.addView(logScroll, lslp);
        root.addView(card3);

        TextView foot = new TextView(this);
        foot.setText("风险提示：不写系统分区，不存在刷坏分区导致需要救砖；最坏情况是内核 oops 导致黑屏/重启，极端情况下可能丢失未保存数据。重启后 root 即失效。");
        foot.setTextSize(11);
        foot.setTextColor(C_SUB);
        foot.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams flp = lpTop(dp(12));
        root.addView(foot, flp);

        return sv;
    }

    private LinearLayout.LayoutParams lpTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        return lp;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(Color.WHITE, 16, 0xFFE2E8F0, 1));
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView cardTitle(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(C_INK);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView actionButton(String title, String caption, int bg, int fg, int accent, boolean outlined) {
        TextView b = new TextView(this);
        b.setText(title + "\n" + caption);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setLineSpacing(dp(3), 1f);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        if (outlined) {
            b.setBackground(round(0xFFFFFFFF, 12, accent, 1));
            b.setTextColor(accent);
        } else {
            b.setBackground(round(bg, 12, 0, 0));
        }
        b.setElevation(dp(1));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    private TextView pillButton(String s, int bg, int fg) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(fg);
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        t.setBackground(round(bg, 100, 0, 0));
        t.setClickable(true);
        return t;
    }

    private void appendLog(String s) {
        ui.post(() -> {
            logBuf.append(s);
            if (logBuf.length() > 80000) logBuf.delete(0, logBuf.length() - 60000);
            logView.setText(logBuf.toString());
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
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
        try {
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private void ensureShizuku(boolean interactive) {
        if (!shizukuReady()) {
            appendLog("[-] Shizuku 未运行（pingBinder 失败）。\n" +
                    "    请先启动 Shizuku：\n" +
                    "    · Android 11+：设置 → 开发者选项 → 无线调试 → 配对，在 Shizuku App 里启动\n" +
                    "    · Android 10：电脑本地 adb 执行一次 Shizuku 的 start.sh\n");
            if (interactive) toast("请先启动 Shizuku");
            setPill("Shizuku 未运行", 0xFFD97706);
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
        StringBuilder sb = new StringBuilder();
        sb.append("机型   ").append(android.os.Build.MODEL).append(" / ").append(android.os.Build.MANUFACTURER).append('\n');
        sb.append("系统   Android ").append(android.os.Build.VERSION.RELEASE)
                .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n");
        sb.append("内核   ").append(System.getProperty("os.version", "?")).append('\n');
        boolean modelOk = EXPECT_MODEL.equalsIgnoreCase(android.os.Build.MODEL);
        boolean kernOk = System.getProperty("os.version", "").contains(EXPECT_KERNEL);
        if (!modelOk) sb.append("⚠ 机型不匹配，不要在本机运行！\n");
        if (!kernOk) sb.append("⚠ 内核版本不匹配，不要在本机运行！\n");
        sb.append("Shizuku ").append(shizukuReady() ? "运行中" : "未运行")
                .append(" · ").append(shizukuReady() ? (shizukuGranted() ? "已授权" : "未授权") : "-").append('\n');
        statusView.setText(sb.toString());

        if (!shizukuReady()) { setPill("等待 Shizuku", 0xFFD97706); return; }
        if (!shizukuGranted()) { setPill("等待授权", 0xFFD97706); ensureShizuku(false); return; }

        bg.execute(() -> {
            try {
                String bootId = runSimple("cat /proc/sys/kernel/random/boot_id").trim();
                String guard = runSimple("ls " + TMP + ".ksu_tried_" + bootId + " 2>/dev/null").trim();
                String enf = runSimple("getenforce").trim();
                String ksu = runSimple("grep -q '^kernelsu ' /proc/modules && echo loaded || echo none").trim();
                String up = runSimple("uptime").trim();
                String su = runSimple("/system/bin/su -c id 2>/dev/null | head -1").trim();
                boolean loaded = ksu.contains("loaded");
                boolean suOk = su.contains("uid=0");
                StringBuilder s2 = new StringBuilder(sb);
                s2.append("SELinux  ").append(enf).append(" · KernelSU  ").append(loaded ? "已加载" : "未加载").append('\n');
                s2.append("开机时长 ").append(up).append('\n');
                s2.append("su 状态  ").append(suOk ? "可用（uid=0）" : "不可用").append('\n');
                s2.append("本次开机 ").append(guard.isEmpty() ? "未尝试（可以点 ②）" : "已尝试（请重启后再点 ②）").append('\n');
                ui.post(() -> {
                    statusView.setText(s2.toString());
                    if (suOk) setPill("临时 Root 已生效", C_GREEN);
                    else if (loaded) setPill("KernelSU 已加载", C_BLUE);
                    else if (!guard.isEmpty()) setPill("本次开机已尝试 · 请重启", C_AMBER);
                    else if (!modelOk || !kernOk) setPill("设备/内核不匹配", C_RED);
                    else setPill("就绪 · 可一键获取 Root", C_GREEN);
                });
            } catch (Throwable t) {
                appendLog("[!] 刷新 shell 状态失败: " + t + "\n");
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
        CmdResult r = exec(new String[]{"sh", "-c", cmd}, null, 30000);
        return r.out;
    }

    private CmdResult exec(String[] argv, byte[] stdin, long timeoutMs) throws Exception {
        if (!shizukuReady() || !shizukuGranted())
            throw new IOException("Shizuku 未就绪或未授权");
        Process p = newProcess(argv);
        try (OutputStream os = p.getOutputStream()) {
            if (stdin != null) os.write(stdin);
        } catch (Throwable ignored) {
        }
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
                    if (System.currentTimeMillis() > deadline) {
                        try { p.destroy(); } catch (Throwable ignored) {}
                        break;
                    }
                    Thread.sleep(25);
                }
            } catch (IOException e) {
                break;
            }
        }
        int code = -1;
        try { code = p.waitFor(); } catch (Throwable ignored) {}
        CmdResult r = new CmdResult();
        r.code = code;
        r.out = bos.toString("UTF-8");
        return r;
    }

    /** 长任务：实时把输出打到界面 */
    private int execStreaming(String cmd) throws Exception {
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
                appendLog(cur.substring(0, idx + 1));
                cur.delete(0, idx + 1);
            }
        }
        if (cur.length() > 0) appendLog(cur.toString() + "\n");
        int code = -1;
        try { code = p.waitFor(); } catch (Throwable ignored) {}
        return code;
    }

    private String md5Of(String path) throws Exception {
        return runSimple("md5sum " + path + " 2>/dev/null").trim();
    }

    private void deployAsset(String name, int idx) throws Exception {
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
            if (!ok) appendLog("[!] stdin 写入后校验不符，改用 base64 分块写入\n");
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
            appendLog("[-] 请先点 ① 启动/授权 Shizuku\n");
            ensureShizuku(true);
            return;
        }
        if (!EXPECT_MODEL.equalsIgnoreCase(android.os.Build.MODEL)
                || !System.getProperty("os.version", "").contains(EXPECT_KERNEL)) {
            new AlertDialog.Builder(this)
                    .setTitle("机型 / 内核不匹配")
                    .setMessage("本 App 只适配 " + EXPECT_MODEL + " / " + EXPECT_KERNEL +
                            "。\n当前：" + android.os.Build.MODEL + " / " + System.getProperty("os.version") +
                            "\n强行运行可能变砖或重启。仍要继续吗？")
                    .setPositiveButton("仍然运行", (d, w) -> doRun())
                    .setNegativeButton("取消", null).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("确认获取临时 Root？")
                .setMessage("1. 同一次开机只允许尝试一次；失败后请重启再试，不要重复点击。\n" +
                        "2. 过程中会短暂把 SELinux 切到 Permissive 并写入内核内存，小概率导致冻结/重启（重启即恢复）。\n" +
                        "3. 不写任何系统分区，重启后 root 失效。")
                .setPositiveButton("开始", (d, w) -> doRun())
                .setNegativeButton("取消", null).show();
    }

    private void doRun() {
        if (!running.compareAndSet(false, true)) return;
        busy = true;
        btnRun.setAlpha(0.5f);
        setPill("正在运行…", C_BLUE);
        bg.execute(() -> {
            try {
                appendLog("\n========== 开始 ==========\n");
                String bootId = runSimple("cat /proc/sys/kernel/random/boot_id").trim();
                String guard = runSimple("ls " + TMP + ".ksu_tried_" + bootId + " 2>/dev/null").trim();
                if (!guard.isEmpty()) {
                    appendLog("[-] 本次开机已经尝试过（" + guard + "）。\n[-] 请重启设备后再点 ②；同一 boot 重复触发 UAF 容易 panic。\n");
                    toast("本次开机已尝试过，请重启后再试");
                    return;
                }
                runSimple("mkdir -p " + TMP + "catch && chmod 777 " + TMP + "catch");
                for (int i = 0; i < ASSETS.length; i++) deployAsset(ASSETS[i], i);
                runSimple("chmod 755 " + TMP + "ksu-load " + TMP + "ksu-restore.sh " +
                        TMP + "ksud " + TMP + "ksu-grant " + TMP + "ksu-setlabel; sync");
                appendLog("[*] 执行 " + TMP + "ksu-restore.sh ...\n");
                int code = execStreaming("sh " + TMP + "ksu-restore.sh");
                appendLog("[*] 脚本退出码=" + code + "\n");
                if (code == 0) {
                    appendLog("[+] 完成：临时 Root 已就绪（本次开机有效）。\n");
                    toast("临时 Root 成功！");
                } else {
                    appendLog("[-] 未成功：本次开机不要再试（再触发 UAF 可能 panic）。重启后点 ② 再来一次。\n");
                    toast("本次未成功，请重启后再试");
                }
            } catch (Throwable t) {
                appendLog("[-] 异常: " + t + "\n");
            } finally {
                running.set(false);
                busy = false;
                ui.post(() -> btnRun.setAlpha(1f));
                refreshStatus();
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
        toast("未找到 KernelSU / SukiSU 管理器，请先安装 SukiSU-Nova v3.0.0 APK");
    }
}