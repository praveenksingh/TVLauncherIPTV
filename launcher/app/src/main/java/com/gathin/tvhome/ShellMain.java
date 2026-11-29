package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Intent;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Fast Home redirect helper for Fire OS 6. Runs as the adb shell user, started with:
 *   CLASSPATH=<this apk> app_process /system/bin --nice-name=tvhome_home com.gathin.tvhome.ShellMain <this apk>
 *
 * Android holds back activity starts from ordinary apps for 5 seconds after a Home press; the shell user is
 * exempt. This process watches the system log for the Home key opening Amazon's home screen and opens the
 * launcher at once. It also puts the TV to sleep when the launcher's sleep timer asks (log tag TvHomeCmd).
 * Start it from a computer over adb (firetv-clean/start-fast-home.sh). The launcher also tries to start it through
 * the TV's own ADB service (LocalAdb), but Fire OS 6.7.1.1 refuses ADB connections from the TV itself, so on that
 * build it has to be started from a computer again after each reboot. It exits when the launcher's APK is gone (uninstall or update), and `pkill -f tvhome_home` stops it.
 * No root; it has only what `adb shell` has.
 */
public final class ShellMain {

    public static void main(String[] args) throws Exception {
        File apk = args.length > 0 ? new File(args[0]) : null;
        Object am = Class.forName("android.app.ActivityManagerNative").getMethod("getDefault").invoke(null);
        Method start = null;
        for (Method m : am.getClass().getMethods()) {
            if (m.getName().equals("startActivityAsUser")) start = m;
        }
        if (start == null) throw new IllegalStateException("startActivityAsUser not found");
        Intent open = new Intent()
                .setComponent(new ComponentName("com.gathin.tvhome", "com.gathin.tvhome.MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        Class<?>[] types = start.getParameterTypes();
        Object[] call = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            if (types[i] == Intent.class) call[i] = open;
            else if (types[i] == int.class) call[i] = 0;
            else call[i] = null;
        }
        System.out.println("tvhome_home: watching for Home");
        while (true) {
            // Two buffers only: ActivityManager's START lines are in the system buffer, the launcher's TvHomeCmd line
            // (an app's own log) in the main one. The crash buffer is not read.
            Process logcat = new ProcessBuilder("logcat", "-b", "main", "-b", "system", "-v", "brief", "-T", "1",
                    "ActivityManager:I", "TvHomeCmd:I", "*:S")
                    .redirectErrorStream(true).start();
            BufferedReader in = new BufferedReader(new InputStreamReader(logcat.getInputStream()));
            String line;
            while ((line = in.readLine()) != null) {
                if (line.contains("TvHomeCmd") && line.contains("sleep-now")) {
                    // Sleep timer in the launcher: it cannot sleep the TV itself, the shell user can.
                    try {
                        Runtime.getRuntime().exec(new String[]{"input", "keyevent", "223"});
                    } catch (Exception e) {
                        System.out.println("tvhome_home: sleep failed: " + e);
                    }
                    continue;
                }
                if (line.contains("START u0")
                        && line.contains("cat=[android.intent.category.HOME]")
                        && line.contains("cmp=com.amazon.tv.launcher/")
                        && line.contains("from uid 1000")) {
                    if (apk != null && !apk.exists()) return;   // launcher removed or updated: stop
                    try {
                        start.invoke(am, call);
                    } catch (Exception e) {
                        System.out.println("tvhome_home: start failed: " + e);
                    }
                }
            }
            logcat.destroy();
            if (apk != null && !apk.exists()) return;
            Thread.sleep(2000);
        }
    }
}
