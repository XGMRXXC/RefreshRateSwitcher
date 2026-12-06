package com.dsh.refreshswitch;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 前台应用监测 + 按应用自动切换刷新率。
 *
 * 规则存在 cfg 的 auto_rules 里，格式 "pkg=fps;pkg=fps;"。
 * 进入命中规则的应用时：记住当前刷新率与锁定状态 → 切到规则值（不改变锁定开关）；
 * 停留期间若被系统/游戏覆盖回其他刷新率：自动兜底重设；
 * 离开该应用时：恢复记住的刷新率与锁定状态。修改规则与恢复时给 toast 提示。
 */
public final class AutoRules {

    private static final String KEY_AUTO = "auto_enabled";
    private static final String KEY_SHOW_SYSTEM = "auto_show_system";
    private static final String KEY_RULES = "auto_rules";

    private static final Pattern PKG_IN_DUMP = Pattern.compile("([a-zA-Z][a-zA-Z0-9_]*(?:\\.[a-zA-Z0-9_]+)+)/");
    private static final Object LOCK = new Object();

    // ---------------- 运行时状态 ----------------
    private static volatile String lastFg = null;        // 上一次的前台包名
    private static volatile String activePkg = null;     // 当前正在被自动化接管的应用
    private static volatile int activeRuleFps = -1;      // 当前接管应用的规则目标刷新率
    private static volatile int savedFps = -1;           // 接管前的刷新率
    private static volatile boolean savedLock = true;    // 接管前的锁定开关
    private static volatile int savedLockFps = -1;       // 接管前的锁定目标
    private static volatile long lastEnforceAt = 0L;     // 上次规则兜底重设时间

    private AutoRules() {}

    // ---------------- 偏好 ----------------

    public static boolean isEnabled(Context ctx) {
        return SwitchService.prefs(ctx).getBoolean(KEY_AUTO, false);
    }

    public static void setEnabled(Context ctx, boolean on) {
        SwitchService.prefs(ctx).edit().putBoolean(KEY_AUTO, on).apply();
        if (!on) {
            synchronized (LOCK) {
                reset();
            }
        }
        Daemon.sync(ctx);
    }

    public static boolean isShowSystem(Context ctx) {
        return SwitchService.prefs(ctx).getBoolean(KEY_SHOW_SYSTEM, false);
    }

    public static void setShowSystem(Context ctx, boolean show) {
        SwitchService.prefs(ctx).edit().putBoolean(KEY_SHOW_SYSTEM, show).apply();
    }

    private static Map<String, Integer> rules(Context ctx) {
        Map<String, Integer> map = new HashMap<>();
        String raw = SwitchService.prefs(ctx).getString(KEY_RULES, "");
        if (raw == null) return map;
        for (String part : raw.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            try {
                map.put(part.substring(0, eq), Integer.parseInt(part.substring(eq + 1).trim()));
            } catch (Throwable ignored) {
            }
        }
        return map;
    }

    private static void saveRules(Context ctx, Map<String, Integer> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            sb.append(e.getKey()).append('=').append(e.getValue()).append(';');
        }
        SwitchService.prefs(ctx).edit().putString(KEY_RULES, sb.toString()).apply();
    }

    /** 全部规则（只读副本）。 */
    public static Map<String, Integer> allRules(Context ctx) { return new HashMap<>(rules(ctx)); }

    /** 该应用的规则值（fps），没有规则返回 -1。 */
    public static int ruleFps(Context ctx, String pkg) {
        Integer v = rules(ctx).get(pkg);
        return v == null ? -1 : v;
    }

    public static int ruleCount(Context ctx) {
        return rules(ctx).size();
    }

    /** 设置/清除某应用的规则（fps <= 0 表示清除），并 toast 提示。 */
    public static void setRule(Context ctx, String pkg, int fps) {
        Map<String, Integer> map = rules(ctx);
        if (fps <= 0) map.remove(pkg);
        else map.put(pkg, fps);
        saveRules(ctx, map);
        Daemon.sync(ctx);

        String label = appLabel(ctx, pkg);
        String msg = fps <= 0
                ? "已关闭「" + label + "」的自动切换"
                : "「" + label + "」打开时自动切到 " + fps + "Hz";
        toast(ctx, msg);

        // 规则被改的应用正好在前台：放到后台线程立即生效，避免阻塞 UI 线程
        final Context appCtx = ctx.getApplicationContext();
        new Thread(() -> {
            synchronized (LOCK) {
                if (fps > 0 && pkg.equals(lastFg)) {
                    boolean keepSaved = pkg.equals(activePkg);
                    apply(appCtx, pkg, fps, false, keepSaved);
                } else if (fps <= 0 && pkg.equals(activePkg)) {
                    restore(appCtx, true);
                }
            }
        }, "auto-rule-apply").start();
    }

    // ---------------- 前台应用 ----------------

    /** 忽略系统临时浮层（通知栏、音量条、权限弹窗等），避免误判离开前台应用。 */
    private static boolean isTransientOverlay(String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        return "com.android.systemui".equals(pkg)
                || "android".equals(pkg)
                || "com.android.permissioncontroller".equals(pkg)
                || "com.lbe.security.miui".equals(pkg);
    }

    /** 读取当前前台包名（需 root）。优先 dumpsys window displays，回退 dumpsys activity activities。 */
    public static String foregroundPackage() {
        // 1) 优先查窗口焦点：速度快、无 dumpsys activity 的 EPIPE 噪声，且支持分屏/小窗真实焦点
        String winDump = ModeUtil.suOut("dumpsys window displays | grep -E 'mCurrentFocus|mFocusedApp'");
        if (winDump != null && !winDump.isEmpty()) {
            for (String line : winDump.split("\n")) {
                if (line.contains("mCurrentFocus=")) {
                    String p = extract(line);
                    if (p != null && !isTransientOverlay(p)) return p;
                }
            }
            for (String line : winDump.split("\n")) {
                if (line.contains("mFocusedApp=")) {
                    String p = extract(line);
                    if (p != null && !isTransientOverlay(p)) return p;
                }
            }
        }

        // 2) 回退 Activity 栈：优先匹配 topResumedActivity，再匹配 mResumedActivity
        String actDump = ModeUtil.suOut("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'");
        if (actDump != null && !actDump.isEmpty()) {
            for (String line : actDump.split("\n")) {
                if (line.contains("topResumedActivity")) {
                    String p = extract(line);
                    if (p != null && !isTransientOverlay(p)) return p;
                }
            }
            for (String line : actDump.split("\n")) {
                if (line.contains("mResumedActivity")) {
                    String p = extract(line);
                    if (p != null && !isTransientOverlay(p)) return p;
                }
            }
        }
        return null;
    }

    private static String extract(String dump) {
        if (dump == null || dump.isEmpty()) return null;
        Matcher m = PKG_IN_DUMP.matcher(dump);
        while (m.find()) {
            String p = m.group(1);
            // 过滤掉 dump 里的类名/进程名噪声
            if (p.startsWith("android.") || p.startsWith("com.android.internal")) continue;
            return p;
        }
        return null;
    }

    // ---------------- 主循环 ----------------

    /** 周期调用（运行在 SwitchService 后台线程）；allowToast 仅在前台服务进程里为 true。 */
    public static void tick(Context ctx, boolean allowToast) {
        if (!isEnabled(ctx)) {
            synchronized (LOCK) {
                if (activePkg != null) restore(ctx, allowToast);
                lastFg = null;
            }
            return;
        }
        String fg;
        try {
            fg = foregroundPackage();
        } catch (Throwable t) {
            return;
        }
        if (fg == null) return;

        synchronized (LOCK) {
            int wantFps = ruleFps(ctx, fg);

            if (!fg.equals(lastFg)) {
                String prev = lastFg;
                lastFg = fg;
                Log.d(ModeUtil.TAG, "auto fg: " + prev + " -> " + fg + " (rule=" + wantFps + ")");

                boolean hadActive = (activePkg != null);
                // 离开被接管的应用：若新前台无规则则恢复；若新前台也有规则则保留接管前保存的原始状态直接切挡
                if (hadActive && !fg.equals(activePkg)) {
                    if (wantFps <= 0) {
                        restore(ctx, allowToast);
                        return;
                    } else {
                        activePkg = null;
                        activeRuleFps = -1;
                    }
                }

                if (wantFps > 0 && !fg.equals(activePkg)) {
                    apply(ctx, fg, wantFps, allowToast, hadActive);
                }
                return;
            }

            // 前台包名未变：
            // 1) 若该应用有规则但尚未接管（例如刚开启自动化/服务刚拉起/上次下发失败），立即补触发
            if (wantFps > 0 && !fg.equals(activePkg)) {
                apply(ctx, fg, wantFps, allowToast, false);
                return;
            }
            // 2) 若规则被清除，立即恢复
            if (wantFps <= 0 && fg.equals(activePkg)) {
                restore(ctx, allowToast);
                return;
            }
            // 3) 若正在接管且应用/HyperOS 后台把刷新率覆盖回了其他挡位，静默重设一次（即使未开全局锁定）
            if (wantFps > 0 && fg.equals(activePkg)) {
                if (activeRuleFps != wantFps) {
                    apply(ctx, fg, wantFps, allowToast, true);
                    return;
                }
                long now = System.currentTimeMillis();
                if (now - lastEnforceAt >= 1200L) {
                    int cur = ModeUtil.realPanelFps();
                    if (cur > 0 && cur != wantFps) {
                        ModeUtil.Mode m = ModeUtil.findByFps(ctx, wantFps, 1);
                        if (m != null) {
                            lastEnforceAt = now;
                            Log.i(ModeUtil.TAG, "auto enforce: " + fg + " real=" + cur + " -> " + wantFps + "Hz");
                            if (savedLock) SwitchService.lockTo(ctx, m.id, wantFps);
                            else ModeUtil.applyMode(ctx, m.id);
                            OverlayPanel.refresh();
                        }
                    }
                }
            }
        }
    }

    private static void apply(Context ctx, String pkg, int fps, boolean allowToast, boolean keepSaved) {
        // 记住进入前的状态（从规则应用 A 直接切到规则应用 B 时保留进入 A 之前的原始状态）
        if (!keepSaved || savedFps <= 0) {
            savedFps = ModeUtil.currentFps(ctx);
            savedLock = SwitchService.isLockEnabled(ctx);
            savedLockFps = SwitchService.lockedFps(ctx);
        }

        ModeUtil.Mode m = ModeUtil.findByFps(ctx, fps, 1);
        if (m == null) {
            Log.w(ModeUtil.TAG, "auto: no mode for " + fps + "Hz");
            return;
        }
        activePkg = pkg;
        activeRuleFps = fps;
        lastEnforceAt = System.currentTimeMillis();
        // 触发自动化时**不改变锁定状态**：原本锁定就只改锁定目标，原本未锁定（含 LTPO 设备）
        // 只切换刷新率，绝不自动开启锁定。
        if (savedLock) {
            SwitchService.lockTo(ctx, m.id, fps);
        } else {
            ModeUtil.applyMode(ctx, m.id);
        }
        OverlayPanel.refresh();
        Log.i(ModeUtil.TAG, "auto: " + pkg + " -> " + fps + "Hz (saved " + savedFps + ", lock=" + savedLock + ")");
        if (allowToast) toast(ctx, appLabel(ctx, pkg) + " → " + fps + "Hz");
    }

    private static void restore(Context ctx, boolean allowToast) {
        if (activePkg == null) {
            savedFps = -1;
            activeRuleFps = -1;
            return;
        }
        String from = appLabel(ctx, activePkg);
        int back = savedFps;
        boolean lock = savedLock;
        int lockFps = savedLockFps;
        reset();

        int backFps = (lock && lockFps > 0) ? lockFps : back;
        if (backFps <= 0) backFps = ModeUtil.currentFps(ctx);
        ModeUtil.Mode m = ModeUtil.findByFps(ctx, backFps, 1);
        if (m != null) {
            if (lock && lockFps > 0) {
                SwitchService.lockTo(ctx, m.id, lockFps);
            } else {
                SwitchService.setLockEnabled(ctx, false);
                ModeUtil.applyMode(ctx, m.id);
            }
        }
        OverlayPanel.refresh();
        Log.i(ModeUtil.TAG, "auto: restore after " + from + " -> " + backFps + "Hz");
        if (allowToast) toast(ctx, "已恢复 " + backFps + "Hz");
    }

    private static void reset() {
        activePkg = null;
        activeRuleFps = -1;
        savedFps = -1;
        savedLock = true;
        savedLockFps = -1;
        lastEnforceAt = 0L;
    }

    // ---------------- 工具 ----------------

    public static String appLabel(Context ctx, String pkg) {
        try {
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence l = pm.getApplicationLabel(ai);
            if (l != null && l.length() > 0) return l.toString();
        } catch (Throwable ignored) {
        }
        return pkg;
    }

    /** 应用图标（失败返回 null）。 */
    public static android.graphics.Bitmap appIcon(Context ctx, String pkg) {
        try {
            PackageManager pm = ctx.getPackageManager();
            android.graphics.drawable.Drawable d = pm.getApplicationIcon(pkg);
            // 自适应图标的 intrinsic 尺寸是 -1：必须用固定尺寸兜底，
            // 否则会画出 1x1 的位图（表现就是「图标不显示」）
            int w = d.getIntrinsicWidth();
            int h = d.getIntrinsicHeight();
            if (w <= 0 || h <= 0) {
                int px = (int) (48 * ctx.getResources().getDisplayMetrics().density);
                w = px;
                h = px;
            }
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    w, h, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            d.setBounds(0, 0, w, h);
            d.draw(canvas);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void toast(Context ctx, String msg) {
        if (!SwitchService.isToastEnabled(ctx)) return;
        try {
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(ctx.getApplicationContext(), msg, Toast.LENGTH_SHORT).show());
        } catch (Throwable ignored) {
        }
    }

    /** 应用列表（root 读取包名 + PackageManager 取名称）。 */
    public static List<String[]> installedApps(Context ctx, boolean includeSystem) {
        List<String[]> list = new ArrayList<>();
        String out = ModeUtil.suOut("pm list packages" + (includeSystem ? "" : " -3"));
        if (out == null) out = "";
        PackageManager pm = ctx.getPackageManager();
        Map<String, String> labels = new HashMap<>();
        for (String line : out.split("\n")) {
            line = line.trim();
            if (!line.startsWith("package:")) continue;
            String pkg = line.substring("package:".length()).trim();
            if (pkg.isEmpty()) continue;
            String label = appLabel(ctx, pkg);
            list.add(new String[]{pkg, label});
            labels.put(pkg, label);
        }
        if (list.isEmpty()) {
            // root 不可用时退回 PackageManager
            List<ApplicationInfo> infos = pm.getInstalledApplications(0);
            for (ApplicationInfo ai : infos) {
                boolean sys = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (sys && !includeSystem) continue;
                String pkg = ai.packageName;
                CharSequence l = pm.getApplicationLabel(ai);
                list.add(new String[]{pkg, l == null ? pkg : l.toString()});
            }
        }
        Collections.sort(list, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) {
                return a[1].compareToIgnoreCase(b[1]);
            }
        });
        return list;
    }
}
