package com.nefanizzz.neorigin;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.DataOutputStream;

public class SoftRebootExecutor {

    private static final Handler UI = new Handler(Looper.getMainLooper());

    /**
     * Run a command as root. Tries several su invocation styles so it works across
     * Magisk / KernelSU / exploit-based roots. Returns true only if a root shell
     * actually accepted the command (exit code 0).
     */
    public static boolean runAsRoot(String command) {
        // 1. Non-interactive: su -c "cmd"  (works on Magisk & KernelSU)
        for (String bin : new String[]{"su", "/system/bin/su", "/system/xbin/su"}) {
            try {
                Process p = Runtime.getRuntime().exec(new String[]{bin, "-c", command});
                int code = p.waitFor();
                if (code == 0) return true;
            } catch (Throwable ignored) {}
        }
        // 2. Interactive: pipe the command into `su` stdin
        try {
            Process p = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(p.getOutputStream());
            os.writeBytes(command + "\n");
            os.flush();
            os.writeBytes("exit\n");
            os.flush();
            return p.waitFor() == 0;
        } catch (Throwable ignored) {}
        return false;
    }

    /** Quick check whether the app can actually obtain uid 0. */
    public static boolean hasRoot() {
        return runAsRoot("id | grep -q 'uid=0' || [ \"$(id -u)\" = \"0\" ]");
    }

    private static void run(final Context ctx, final String command) {
        new Thread(() -> {
            boolean ok = runAsRoot(command);
            if (!ok && ctx != null) {
                UI.post(() -> Toast.makeText(ctx,
                        "Root недоступен. Разрешите NeOrigin root-доступ в KernelSU.",
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    public static void executeSoftReboot() {
        executeSoftReboot(null);
    }

    public static void executeSoftReboot(Context ctx) {
        run(ctx, "svc power reboot userspace || svc power reboot soft || "
                + "(setprop ctl.restart zygote && setprop ctl.restart zygote_secondary)");
    }

    public static void softReboot() {
        executeSoftReboot(null);
    }

    public static void softReboot(Context ctx) {
        executeSoftReboot(ctx);
    }

    public static void restartSystemUI() {
        restartSystemUI(null);
    }

    public static void restartSystemUI(Context ctx) {
        run(ctx, "pkill -f com.android.systemui");
    }

    public static void restartMusicWidget() {
        run(null, "pkill -f com.vivo.musicwidgetmix");
    }

    public static void restartProcess(final String pkg) {
        restartProcess(pkg, null);
    }

    public static void restartProcess(final String pkg, Context ctx) {
        run(ctx, "pkill -f " + pkg);
    }
}
