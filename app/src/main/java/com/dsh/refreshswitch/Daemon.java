package com.dsh.refreshswitch;

import android.content.Context;
import android.util.Log;
import android.view.Display;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 免冻结 root 守护进程（运行在 UID 0 且主动迁出 /apps/uid_* cgroup，彻底免疫 HyperOS SmartPower / Aurogon / Millet 冻结）：
 *
 * 1) 无论常驻通知是否开启，只要有 root 且开启了「自动化」或「锁定」或关闭了通知，
 *    均由本守护进程负责前台应用监测、按应用自动切挡/兜底/恢复、以及全局锁定维持；
 * 2) 适配 HyperOS SurfaceFlinger 1035 接口的 3 秒冷却限制（< 3000000000 ns 报 too often）：
 *    冷却期内先立即写 settings/cmd display，并记录 PENDING_SF_FPS，冷却结束瞬间自动补发 SF 1035 并校验；
 * 3) 进/退规则应用时通过 `am start-foreground-service` 唤醒 SwitchService 弹 Toast 并刷新常驻通知，
 *    即使应用进程处于冻结态也能即时弹出 Toast。
 */
public final class Daemon {

    public static final String ACTION_DAEMON_EVENT = "com.dsh.refreshswitch.DAEMON_EVENT";
    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_FPS = "fps";
    public static final String EXTRA_MSG = "msg";

    private static final String DIR = "/data/local/tmp";
    private static final String SH = DIR + "/rs_daemon.sh";
    private static final String STATE = DIR + "/rs_state";
    private static final String STATE_TMP = DIR + "/rs_state.tmp";
    private static final String RUN = DIR + "/rs_daemon.run";
    private static final String PIDF = DIR + "/rs_daemon.pid";
    private static final String LOG = DIR + "/rs_daemon.log";

    private static final String SYS_FPS =
            "/sys/devices/virtual/mi_display/disp_feature/disp-DSI-0/dynamic_fps";
    private static final int SF_CODE = 1035;
    /** 脚本版本戳：升级脚本逻辑后自动重启旧版本守护。 */
    private static final String SCRIPT_VER = "v4_sf_cooldown_toast";

    /** 按进程名精确匹配并结束所有守护实例（避免残留旧实例重复下发）。 */
    private static final String KILL_ALL =
            "for p in $(ps -A -o PID,ARGS 2>/dev/null "
            + "| awk '/sh \\/data\\/local\\/tmp\\/rs_daemon\\.sh$/ {print $1}'); "
            + "do kill $p 2>/dev/null; done; ";

    private static volatile int cachedPid = -1;
    private static volatile long cachedAt = 0L;
    private static volatile boolean checking = false;

    private Daemon() {}

    // ---------------- 状态查询 ----------------

    /** 守护进程 pid；异步刷新缓存，调用不会阻塞主线程。 */
    public static int pid() {
        long now = System.currentTimeMillis();
        if (!checking && now - cachedAt > 3000) {
            checking = true;
            new Thread(() -> {
                int p = readPid();
                cachedPid = p;
                cachedAt = System.currentTimeMillis();
                checking = false;
            }, "daemon-pid").start();
        }
        return cachedPid;
    }

    public static boolean isRunning() { return pid() > 0; }

    /** 同步检测当前守护是否在运行（仅在后台线程调用）。 */
    public static boolean isRunningSync() {
        int p = readPid();
        cachedPid = p;
        cachedAt = System.currentTimeMillis();
        return p > 0;
    }

    /** 当前配置下是否应该运行 root 守护。 */
    public static boolean shouldRun(Context ctx) {
        if (!SwitchService.isEnabled(ctx)) return false;
        return !SwitchService.isNotifyEnabled(ctx)
                || AutoRules.isEnabled(ctx)
                || SwitchService.isLockEnabled(ctx);
    }

    private static int readPid() {
        String out = ModeUtil.suOut("p=$(cat " + PIDF + " 2>/dev/null); "
                + "if [ -n \"$p\" ] && [ -d /proc/$p ] && grep -q '" + SCRIPT_VER + "' " + SH + " 2>/dev/null; then echo $p; fi; true");
        if (out == null) return -1;
        for (String tok : out.split("\\s+")) {
            try {
                int v = Integer.parseInt(tok.trim());
                if (v > 0) return v;
            } catch (NumberFormatException ignored) {}
        }
        return -1;
    }

    // ---------------- 控制 ----------------

    /** 启动（或重启）守护进程。 */
    public static void start(Context ctx) {
        if (!ModeUtil.hasRoot()) {
            Log.w(ModeUtil.TAG, "daemon start skipped: no root");
            return;
        }
        File script = writeFile(ctx, "daemon.sh", SCRIPT);
        File state = writeState(ctx);
        if (script == null || state == null) return;

        String cmd = KILL_ALL
                + "rm -f " + RUN + "; "
                + "cp '" + script.getAbsolutePath() + "' " + SH + "; "
                + "cp '" + state.getAbsolutePath() + "' " + STATE_TMP + " && mv -f " + STATE_TMP + " " + STATE + "; "
                + "chmod 755 " + SH + "; "
                + "touch " + RUN + "; "
                + "setsid sh " + SH + " >/dev/null 2>&1 </dev/null &";
        Log.i(ModeUtil.TAG, "daemon start (" + SCRIPT_VER + ")");
        ModeUtil.suOut(cmd);
        cachedAt = 0L;
    }

    /** 停止守护进程。 */
    public static void stop() {
        String cmd = "rm -f " + RUN + "; " + KILL_ALL + "rm -f " + PIDF + "; true";
        Log.i(ModeUtil.TAG, "daemon stop");
        ModeUtil.suOut(cmd);
        cachedPid = -1;
        cachedAt = System.currentTimeMillis();
    }

    /** 确保守护处于应有状态，并将最新配置原子同步给守护进程。 */
    public static void ensureSynced(Context ctx) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> ensureSyncedBlocking(app), "daemon-sync").start();
    }

    /** 同步版本（供后台线程调用）。 */
    public static void ensureSyncedBlocking(Context ctx) {
        if (!ModeUtil.hasRoot()) return;
        if (!shouldRun(ctx)) {
            if (isRunningSync()) stop();
            return;
        }
        if (isRunningSync()) {
            syncBlocking(ctx);
        } else {
            start(ctx);
        }
    }

    /** 把当前锁定目标、挡位映射与自动化规则同步给守护进程（不阻塞主线程）。 */
    public static void sync(Context ctx) {
        ensureSynced(ctx);
    }

    private static void syncBlocking(Context ctx) {
        if (!ModeUtil.hasRoot()) return;
        File state = writeState(ctx);
        if (state == null) return;
        ModeUtil.suOut("cp '" + state.getAbsolutePath() + "' " + STATE_TMP
                + " && mv -f " + STATE_TMP + " " + STATE);
    }

    /** 重新拉起（先同步状态再确保在跑）。 */
    public static void restart(Context ctx) {
        stop();
        start(ctx);
    }

    // ---------------- 文件生成 ----------------

    private static File writeState(Context ctx) {
        boolean lockEnabled = SwitchService.isLockEnabled(ctx);
        int lockFps = SwitchService.lockedFps(ctx);
        int capFps = SwitchService.getCapFps(ctx);
        boolean autoEnabled = AutoRules.isEnabled(ctx);
        boolean toastEnabled = SwitchService.isToastEnabled(ctx);
        boolean notifyEnabled = SwitchService.isNotifyEnabled(ctx);
        int dispId = SwitchService.getTargetDisplay(ctx);

        int dispW = 0;
        int dispH = 0;
        Display d = ModeUtil.defaultDisplay(ctx);
        if (d != null && d.getMode() != null) {
            dispW = d.getMode().getPhysicalWidth();
            dispH = d.getMode().getPhysicalHeight();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("enabled=").append(lockEnabled ? 1 : 0).append('\n');
        sb.append("target=").append(lockFps > 0 ? lockFps : "").append('\n');
        sb.append("cap=").append(capFps > 0 ? capFps : "").append('\n');
        sb.append("auto=").append(autoEnabled ? 1 : 0).append('\n');
        sb.append("toast=").append(toastEnabled ? 1 : 0).append('\n');
        sb.append("notify=").append(notifyEnabled ? 1 : 0).append('\n');
        sb.append("disp=").append(dispId).append('\n');
        sb.append("disp_w=").append(dispW > 0 ? dispW : "").append('\n');
        sb.append("disp_h=").append(dispH > 0 ? dispH : "").append('\n');

        List<ModeUtil.Mode> modes = ModeUtil.listModes(ctx);
        Map<Integer, Integer> sfMap = ModeUtil.sfIndexMap();
        for (ModeUtil.Mode m : modes) {
            Integer mapped = sfMap.get(m.id);
            int sfIndex = mapped != null ? mapped : (m.id - 1);
            if (sfIndex < 0) continue;
            sb.append("sf_").append(m.fpsInt()).append('=').append(sfIndex).append('\n');
        }

        if (autoEnabled) {
            Map<String, Integer> all = AutoRules.allRules(ctx);
            for (Map.Entry<String, Integer> e : all.entrySet()) {
                String pkg = e.getKey();
                Integer fps = e.getValue();
                if (pkg == null || pkg.isEmpty() || fps == null || fps <= 0) continue;
                sb.append("rule|").append(pkg).append('|').append(fps).append('|')
                        .append(sanitize(AutoRules.appLabel(ctx, pkg))).append('\n');
            }
        }
        return writeFile(ctx, "daemon.state", sb.toString());
    }

    private static String sanitize(String s) {
        if (s == null) return "";
        return s.replace('|', ' ').replace(':', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }

    private static File writeFile(Context ctx, String name, String content) {
        try {
            File f = new File(ctx.getFilesDir(), name);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
            }
            f.setReadable(true, false);
            return f;
        } catch (Throwable t) {
            Log.e(ModeUtil.TAG, "write " + name + " failed", t);
            return null;
        }
    }

    /** 读取守护日志尾部（调试用）。 */
    public static String log() {
        String s = ModeUtil.suOut("tail -n 40 " + LOG + " 2>/dev/null; true");
        return s == null ? "" : s;
    }

    // ---------------- 守护脚本 ----------------

    private static final String SCRIPT =
            "#!/system/bin/sh\n"
            + "# RefreshRate Switcher " + SCRIPT_VER + " — 免冻结 root 自动化与锁帧守护\n"
            + "D=" + DIR + "\n"
            + "SYS=" + SYS_FPS + "\n"
            + "PIDF=$D/rs_daemon.pid\n"
            + "STATE=$D/rs_state\n"
            + "RUN=$D/rs_daemon.run\n"
            + "LOG=$D/rs_daemon.log\n"
            + "PKG=com.dsh.refreshswitch\n"
            + "\n"
            + "# 主动迁出 /apps/uid_* cgroup，彻底免疫 HyperOS SmartPower / Aurogon / Millet 冻结\n"
            + "echo $$ > /sys/fs/cgroup/cgroup.procs 2>/dev/null\n"
            + "echo $$ > /sys/fs/cgroup/system/cgroup.procs 2>/dev/null\n"
            + "echo -900 > /proc/$$/oom_score_adj 2>/dev/null\n"
            + "\n"
            + "echo $$ > $PIDF\n"
            + "echo \"[$(date '+%m-%d %H:%M:%S')] daemon start (" + SCRIPT_VER + ") pid=$$\" >> $LOG\n"
            + "\n"
            + "LAST_FG=''\n"
            + "ACTIVE_PKG=''\n"
            + "ACTIVE_FPS=''\n"
            + "ACTIVE_LABEL=''\n"
            + "SAVED_FPS=''\n"
            + "SAVED_LOCK=''\n"
            + "SAVED_CLEAR=0\n"
            + "LAST_ENFORCE=0\n"
            + "# HyperOS SurfaceFlinger 1035 接口有严格 3000ms 冷却限制，记录上次调用时间并支持冷却后自动补发\n"
            + "LAST_SF_MS=0\n"
            + "PENDING_SF_FPS=''\n"
            + "TICK=0\n"
            + "\n"
            + "now_ms() {\n"
            + "  MS=$(date '+%s%3N' 2>/dev/null)\n"
            + "  case \"$MS\" in\n"
            + "    *[!0-9]*|'') echo $(( $(date '+%s') * 1000 )) ;;\n"
            + "    *) echo \"$MS\" ;;\n"
            + "  esac\n"
            + "}\n"
            + "\n"
            + "read_cfg() {\n"
            + "  EN=0; TARGET=''; CAP=''; AUTO=0; TOAST=0; NOTIFY=1; DISP=0; DISP_W=''; DISP_H=''\n"
            + "  [ -f \"$STATE\" ] || return\n"
            + "  while IFS='=' read -r k v; do\n"
            + "    case \"$k\" in\n"
            + "      enabled) EN=\"$v\" ;;\n"
            + "      target) TARGET=\"$v\" ;;\n"
            + "      cap) CAP=\"$v\" ;;\n"
            + "      auto) AUTO=\"$v\" ;;\n"
            + "      toast) TOAST=\"$v\" ;;\n"
            + "      notify) NOTIFY=\"$v\" ;;\n"
            + "      disp) DISP=\"$v\" ;;\n"
            + "      disp_w) DISP_W=\"$v\" ;;\n"
            + "      disp_h) DISP_H=\"$v\" ;;\n"
            + "      sf_*) eval \"SF_${k#sf_}=$v\" ;;\n"
            + "    esac\n"
            + "  done < \"$STATE\"\n"
            + "}\n"
            + "\n"
            + "try_sf_apply() {\n"
            + "  SF_F=\"$1\"\n"
            + "  [ -n \"$SF_F\" ] || return\n"
            + "  IDX=''\n"
            + "  eval \"IDX=\\$SF_${SF_F}\"\n"
            + "  [ -n \"$IDX\" ] || return\n"
            + "  TMS=$(now_ms)\n"
            + "  DIFF=$((TMS - LAST_SF_MS))\n"
            + "  if [ \"$DIFF\" -lt 3200 ] && [ \"$LAST_SF_MS\" -gt 0 ]; then\n"
            + "    # 处于 SF 1035 的 3 秒冷却期内：排队等冷却结束后自动补发，绝不丢弃\n"
            + "    PENDING_SF_FPS=\"$SF_F\"\n"
            + "    return\n"
            + "  fi\n"
            + "  LAST_SF_MS=$TMS\n"
            + "  PENDING_SF_FPS=''\n"
            + "  service call SurfaceFlinger " + SF_CODE + " i32 \"$IDX\" >/dev/null 2>&1\n"
            + "  service call SurfaceFlinger 1006 >/dev/null 2>&1\n"
            + "}\n"
            + "\n"
            + "apply_fps() {\n"
            + "  F=\"$1\"; CLEAR_CAP=\"$2\"\n"
            + "  [ -n \"$F\" ] || return\n"
            + "  # 1) 先改 HyperOS 刷新率上限键，避免 DisplayModeDirector 用旧上限拦截后续切换\n"
            + "  if [ \"$CLEAR_CAP\" = \"1\" ]; then\n"
            + "    settings delete secure miui_refresh_rate >/dev/null 2>&1\n"
            + "    settings delete secure user_refresh_rate >/dev/null 2>&1\n"
            + "    settings put system plugin_refresh_rate -1 >/dev/null 2>&1\n"
            + "    setprop persist.sys.refreshswitch.lock_fps 0 >/dev/null 2>&1\n"
            + "  else\n"
            + "    settings put secure miui_refresh_rate \"$F\" >/dev/null 2>&1\n"
            + "    settings put secure user_refresh_rate \"$F\" >/dev/null 2>&1\n"
            + "    settings put system plugin_refresh_rate \"$F\" >/dev/null 2>&1\n"
            + "    setprop persist.sys.refreshswitch.lock_fps \"$F\" >/dev/null 2>&1\n"
            + "  fi\n"
            + "  # 2) 再发 framework 用户首选模式\n"
            + "  if [ -n \"$DISP_W\" ] && [ -n \"$DISP_H\" ]; then\n"
            + "    cmd display set-user-preferred-display-mode \"$DISP_W\" \"$DISP_H\" \"$F\" \"${DISP:-0}\" >/dev/null 2>&1\n"
            + "  fi\n"
            + "  # 3) 最后按 SF 3 秒冷却门控下发 SurfaceFlinger 1035（冷却期内自动排队补发）\n"
            + "  try_sf_apply \"$F\"\n"
            + "}\n"
            + "\n"
            + "notify_app() {\n"
            + "  KIND=\"$1\"; NFPS=\"$2\"; NMSG=\"$3\"\n"
            + "  if [ \"$NOTIFY\" = \"1\" ]; then\n"
            + "    # 显式 start-foreground-service 可瞬间解冻被 HyperOS 冻结的 App 并立即弹出 Toast 与刷新通知\n"
            + "    am start-foreground-service -n $PKG/.SwitchService -a " + ACTION_DAEMON_EVENT + " --es " + EXTRA_KIND + " \"$KIND\" --ei " + EXTRA_FPS + " \"$NFPS\" --es " + EXTRA_MSG + " \"$NMSG\" >/dev/null 2>&1 &\n"
            + "  elif [ \"$TOAST\" = \"1\" ]; then\n"
            + "    am broadcast -a " + ACTION_DAEMON_EVENT + " -p $PKG --es " + EXTRA_KIND + " \"$KIND\" --ei " + EXTRA_FPS + " \"$NFPS\" --es " + EXTRA_MSG + " \"$NMSG\" >/dev/null 2>&1 &\n"
            + "  fi\n"
            + "}\n"
            + "\n"
            + "detect_fg() {\n"
            + "  OUT=$(dumpsys window displays 2>/dev/null | awk '\n"
            + "    function pick(s,   p) {\n"
            + "      while (match(s, /[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+\\//)) {\n"
            + "        p = substr(s, RSTART, RLENGTH - 1)\n"
            + "        s = substr(s, RSTART + RLENGTH)\n"
            + "        if (p == \"com.android.systemui\" || p == \"android\" || p == \"com.android.permissioncontroller\" || p == \"com.lbe.security.miui\") continue\n"
            + "        if (index(p, \"android.\") == 1 || index(p, \"com.android.internal\") == 1) continue\n"
            + "        return p\n"
            + "      }\n"
            + "      return \"\"\n"
            + "    }\n"
            + "    /mCurrentFocus=/ { if (cf == \"\") cf = pick($0) }\n"
            + "    /mFocusedApp=/   { if (fa == \"\") fa = pick($0) }\n"
            + "    END { if (cf != \"\") print cf; else if (fa != \"\") print fa }\n"
            + "  ')\n"
            + "  if [ -n \"$OUT\" ]; then echo \"$OUT\"; return; fi\n"
            + "  dumpsys activity activities 2>/dev/null | awk '\n"
            + "    function pick(s,   p) {\n"
            + "      while (match(s, /[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+\\//)) {\n"
            + "        p = substr(s, RSTART, RLENGTH - 1)\n"
            + "        s = substr(s, RSTART + RLENGTH)\n"
            + "        if (p == \"com.android.systemui\" || p == \"android\" || p == \"com.android.permissioncontroller\" || p == \"com.lbe.security.miui\") continue\n"
            + "        if (index(p, \"android.\") == 1 || index(p, \"com.android.internal\") == 1) continue\n"
            + "        return p\n"
            + "      }\n"
            + "      return \"\"\n"
            + "    }\n"
            + "    /topResumedActivity=/ { if (tr == \"\") tr = pick($0) }\n"
            + "    /mResumedActivity:/   { if (mr == \"\") mr = pick($0) }\n"
            + "    END { if (tr != \"\") print tr; else if (mr != \"\") print mr }\n"
            + "  '\n"
            + "}\n"
            + "\n"
            + "lookup_rule() {\n"
            + "  awk -F'|' -v pkg=\"$1\" '$1==\"rule\" && $2==pkg { print $3 \":\" $4; exit }' \"$STATE\" 2>/dev/null\n"
            + "}\n"
            + "\n"
            + "do_restore() {\n"
            + "  [ -n \"$ACTIVE_PKG\" ] || return\n"
            + "  FROM_LABEL=\"${ACTIVE_LABEL:-$ACTIVE_PKG}\"\n"
            + "  BACK=\"\"\n"
            + "  CLEAR_FLAG=\"$SAVED_CLEAR\"\n"
            + "  if [ \"$SAVED_LOCK\" = \"1\" ] && [ -n \"$TARGET\" ]; then\n"
            + "    BACK=\"$TARGET\"; CLEAR_FLAG=0\n"
            + "  elif [ -n \"$SAVED_FPS\" ] && [ \"$SAVED_FPS\" -gt 0 ] 2>/dev/null; then\n"
            + "    BACK=\"$SAVED_FPS\"\n"
            + "  elif [ -n \"$CAP\" ] && [ \"$CAP\" -gt 0 ] 2>/dev/null; then\n"
            + "    BACK=\"$CAP\"\n"
            + "  fi\n"
            + "  ACTIVE_PKG=''; ACTIVE_FPS=''; ACTIVE_LABEL=''; SAVED_FPS=''; SAVED_LOCK=''; SAVED_CLEAR=0; LAST_ENFORCE=0\n"
            + "  if [ -n \"$BACK\" ]; then\n"
            + "    apply_fps \"$BACK\" \"$CLEAR_FLAG\"\n"
            + "    echo \"[$(date '+%H:%M:%S')] auto restore after $FROM_LABEL -> ${BACK}Hz (clear=${CLEAR_FLAG}, pending_sf=${PENDING_SF_FPS})\" >> $LOG\n"
            + "    notify_app restore \"$BACK\" \"已恢复 ${BACK}Hz\"\n"
            + "  fi\n"
            + "}\n"
            + "\n"
            + "do_enter() {\n"
            + "  EPKG=\"$1\"; EFPS=\"$2\"; ELABEL=\"$3\"; KEEP=\"$4\"\n"
            + "  if [ \"$KEEP\" != \"1\" ] || [ -z \"$SAVED_FPS\" ]; then\n"
            + "    SAVED_LOCK=\"$EN\"\n"
            + "    SAVED_CLEAR=0\n"
            + "    if [ \"$EN\" = \"1\" ] && [ -n \"$TARGET\" ]; then\n"
            + "      SAVED_FPS=\"$TARGET\"\n"
            + "    else\n"
            + "      # 优先读取系统实时生效的刷新率设置（而非过期的 cap 缓存）\n"
            + "      MIUI_R=$(settings get secure miui_refresh_rate 2>/dev/null | tr -d ' \\r\\n')\n"
            + "      if [ -n \"$MIUI_R\" ] && [ \"$MIUI_R\" != \"null\" ] && [ \"$MIUI_R\" -gt 0 ] 2>/dev/null; then\n"
            + "        SAVED_FPS=\"$MIUI_R\"\n"
            + "      else\n"
            + "        SAVED_CLEAR=1\n"
            + "        CUR_F=$(cat $SYS 2>/dev/null | tr -d ' \\r\\n')\n"
            + "        if [ -n \"$CUR_F\" ] && [ \"$CUR_F\" -gt 0 ] 2>/dev/null; then\n"
            + "          SAVED_FPS=\"$CUR_F\"\n"
            + "        elif [ -n \"$CAP\" ] && [ \"$CAP\" -gt 0 ] 2>/dev/null; then\n"
            + "          SAVED_FPS=\"$CAP\"\n"
            + "        fi\n"
            + "      fi\n"
            + "    fi\n"
            + "  fi\n"
            + "  ACTIVE_PKG=\"$EPKG\"; ACTIVE_FPS=\"$EFPS\"; ACTIVE_LABEL=\"${ELABEL:-$EPKG}\"\n"
            + "  LAST_ENFORCE=$(date '+%s')\n"
            + "  apply_fps \"$EFPS\" 0\n"
            + "  echo \"[$(date '+%H:%M:%S')] auto enter $EPKG -> ${EFPS}Hz (saved=${SAVED_FPS}, clear=${SAVED_CLEAR}, lock=${SAVED_LOCK}, pending_sf=${PENDING_SF_FPS})\" >> $LOG\n"
            + "  notify_app enter \"$EFPS\" \"${ACTIVE_LABEL} → ${EFPS}Hz\"\n"
            + "}\n"
            + "\n"
            + "while [ -f $RUN ]; do\n"
            + "  if [ \"$(cat $PIDF 2>/dev/null)\" != \"$$\" ]; then exit 0; fi\n"
            + "  read_cfg\n"
            + "  NOW=$(date '+%s')\n"
            + "\n"
            + "  # 若上次 SF 1035 命中 3 秒冷却而被排队，冷却一过立即补发并校验\n"
            + "  if [ -n \"$PENDING_SF_FPS\" ]; then\n"
            + "    TMS=$(now_ms)\n"
            + "    if [ $((TMS - LAST_SF_MS)) -ge 3200 ]; then\n"
            + "      PF=\"$PENDING_SF_FPS\"\n"
            + "      try_sf_apply \"$PF\"\n"
            + "      echo \"[$(date '+%H:%M:%S')] sf deferred commit -> ${PF}Hz\" >> $LOG\n"
            + "      notify_app sync \"$PF\" \"\"\n"
            + "    fi\n"
            + "  fi\n"
            + "\n"
            + "  if [ \"$AUTO\" = \"1\" ]; then\n"
            + "    FG=$(detect_fg)\n"
            + "    if [ -n \"$FG\" ]; then\n"
            + "      RL=$(lookup_rule \"$FG\")\n"
            + "      WANT_FPS=\"${RL%%:*}\" ; WANT_LABEL=\"${RL#*:}\"\n"
            + "      if [ \"$RL\" = \"$WANT_FPS\" ]; then WANT_LABEL=\"$FG\"; fi\n"
            + "      if [ \"$FG\" != \"$LAST_FG\" ]; then\n"
            + "        LAST_FG=\"$FG\"\n"
            + "        HAD_ACTIVE=0\n"
            + "        if [ -n \"$ACTIVE_PKG\" ] && [ \"$FG\" != \"$ACTIVE_PKG\" ]; then\n"
            + "          HAD_ACTIVE=1\n"
            + "          if [ -z \"$WANT_FPS\" ]; then\n"
            + "            do_restore\n"
            + "          else\n"
            + "            ACTIVE_PKG=''; ACTIVE_FPS=''\n"
            + "          fi\n"
            + "        fi\n"
            + "        if [ -n \"$WANT_FPS\" ] && [ \"$FG\" != \"$ACTIVE_PKG\" ]; then\n"
            + "          do_enter \"$FG\" \"$WANT_FPS\" \"$WANT_LABEL\" \"$HAD_ACTIVE\"\n"
            + "        fi\n"
            + "      else\n"
            + "        if [ -n \"$WANT_FPS\" ] && [ \"$FG\" != \"$ACTIVE_PKG\" ]; then\n"
            + "          do_enter \"$FG\" \"$WANT_FPS\" \"$WANT_LABEL\" 0\n"
            + "        elif [ -z \"$WANT_FPS\" ] && [ \"$FG\" = \"$ACTIVE_PKG\" ]; then\n"
            + "          do_restore\n"
            + "        elif [ -n \"$WANT_FPS\" ] && [ \"$FG\" = \"$ACTIVE_PKG\" ]; then\n"
            + "          if [ \"$WANT_FPS\" != \"$ACTIVE_FPS\" ]; then\n"
            + "            do_enter \"$FG\" \"$WANT_FPS\" \"$WANT_LABEL\" 1\n"
            + "          elif [ -z \"$PENDING_SF_FPS\" ] && [ $((NOW - LAST_ENFORCE)) -ge 4 ]; then\n"
            + "            CUR=$(cat $SYS 2>/dev/null | tr -d ' \\r\\n')\n"
            + "            if [ -n \"$CUR\" ] && [ \"$CUR\" != \"$WANT_FPS\" ]; then\n"
            + "              LAST_ENFORCE=$NOW\n"
            + "              apply_fps \"$WANT_FPS\" 0\n"
            + "              echo \"[$(date '+%H:%M:%S')] auto enforce $FG $CUR -> ${WANT_FPS}Hz\" >> $LOG\n"
            + "            fi\n"
            + "          fi\n"
            + "        fi\n"
            + "      fi\n"
            + "    fi\n"
            + "  elif [ -n \"$ACTIVE_PKG\" ]; then\n"
            + "    do_restore\n"
            + "  fi\n"
            + "\n"
            + "  if [ -z \"$ACTIVE_PKG\" ] && [ -z \"$PENDING_SF_FPS\" ] && [ \"$EN\" = \"1\" ] && [ -n \"$TARGET\" ]; then\n"
            + "    CUR=$(cat $SYS 2>/dev/null | tr -d ' \\r\\n')\n"
            + "    if [ -n \"$CUR\" ] && [ \"$CUR\" != \"$TARGET\" ]; then\n"
            + "      apply_fps \"$TARGET\" 0\n"
            + "      echo \"[$(date '+%H:%M:%S')] lock enforce $CUR -> ${TARGET}Hz\" >> $LOG\n"
            + "    fi\n"
            + "  fi\n"
            + "\n"
            + "  TICK=$((TICK + 1))\n"
            + "  if [ $((TICK % 50)) -eq 0 ]; then\n"
            + "    SZ=$(wc -c < $LOG 2>/dev/null | tr -d ' ')\n"
            + "    if [ -n \"$SZ\" ] && [ \"$SZ\" -gt 65536 ]; then\n"
            + "      tail -n 200 $LOG > $LOG.tmp 2>/dev/null && mv $LOG.tmp $LOG\n"
            + "    fi\n"
            + "  fi\n"
            + "  sleep 0.6\n"
            + "done\n"
            + "\n"
            + "echo \"[$(date '+%m-%d %H:%M:%S')] daemon exit pid=$$\" >> $LOG\n"
            + "if [ \"$(cat $PIDF 2>/dev/null)\" = \"$$\" ]; then rm -f $PIDF; fi\n";
}
